package me.mykindos.betterpvp.clans.service;

import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import me.mykindos.betterpvp.clans.protocol.ClanChange;
import me.mykindos.betterpvp.clans.protocol.ClanDrains;
import me.mykindos.betterpvp.clans.protocol.ClanMembership;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.clans.protocol.ClanReply;
import me.mykindos.betterpvp.clans.protocol.ClanTopics;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.Subjects;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Answers {@link ClanTopics#MUTATE} over NATS and announces each applied mutation on {@link ClanTopics#CHANGED}, on
 * the same subjects and in the same envelope as the servers' message bus.
 * <p>
 * One NATS dispatcher thread handles every mutation, so mutations from every server are applied one after another in
 * the order NATS delivered them. Run a single replica: a second would apply in parallel and lose that order.
 * {@link ClanTopics#MEMBERSHIP} questions are answered on a dispatcher of their own, so reads never wait behind writes.
 */
public class ClanService {

    private static final System.Logger LOG = System.getLogger(ClanService.class.getName());

    private final Connection nats;
    private final ClanStore store;
    private final String prefix;
    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final String origin = "clans-service-" + UUID.randomUUID();
    private Dispatcher dispatcher;
    private Dispatcher lookups;

    /** @param prefix the subject prefix the servers use, which keeps networks sharing a NATS cluster apart */
    public ClanService(@NotNull Connection nats, @NotNull ClanStore store, @NotNull String prefix) {
        this.nats = nats;
        this.store = store;
        this.prefix = prefix;
    }

    public void start() {
        dispatcher = nats.createDispatcher(this::handle);
        dispatcher.subscribe(Subjects.bus(prefix, ClanTopics.MUTATE));
        lookups = nats.createDispatcher(this::answerMembership);
        lookups.subscribe(Subjects.bus(prefix, ClanTopics.MEMBERSHIP));
    }

    public void stop() {
        if (dispatcher != null) {
            nats.closeDispatcher(dispatcher);
        }
        if (lookups != null) {
            nats.closeDispatcher(lookups);
        }
    }

    private void answerMembership(@NotNull Message message) {
        if (message.getReplyTo() == null) {
            return;
        }
        try {
            final NetworkEnvelope request = codec.decode(message.getData());
            if (request.isReply()) {
                return;
            }
            final Map<String, String> asked = request.getPayload();
            final Map<String, String> reply = new HashMap<>();
            store.clanOf(UUID.fromString(asked.get(ClanMembership.PLAYER)), asked.get(ClanMembership.REALM))
                    .ifPresent(clan -> reply.put(ClanMembership.CLAN, Long.toString(clan)));
            nats.publish(message.getReplyTo(), codec.encode(new NetworkEnvelope(ClanTopics.MEMBERSHIP, origin,
                    request.getCorrelationId(), true, reply)));
        } catch (IOException | SQLException | RuntimeException ex) {
            LOG.log(System.Logger.Level.WARNING, "Could not answer a clan membership question", ex);
        }
    }

    private void handle(@NotNull Message message) {
        final NetworkEnvelope request;
        try {
            request = codec.decode(message.getData());
        } catch (IOException ex) {
            LOG.log(System.Logger.Level.WARNING, "Dropped an unreadable clan mutation", ex);
            return;
        }
        if (request.isReply()) {
            return;
        }

        final ClanReply reply = apply(request);
        if (message.getReplyTo() != null) {
            final NetworkEnvelope answer = new NetworkEnvelope(ClanTopics.MUTATE, origin, request.getCorrelationId(),
                    true, reply.toPayload());
            nats.publish(message.getReplyTo(), codec.encode(answer));
        }
    }

    private @NotNull ClanReply apply(@NotNull NetworkEnvelope request) {
        final ClanMutation mutation;
        try {
            mutation = ClanMutation.fromPayload(request.getPayload());
        } catch (IllegalArgumentException | NullPointerException ex) {
            return ClanReply.refused("Malformed mutation: " + ex.getMessage());
        }

        final ClanStore.Applied applied;
        try {
            applied = store.apply(mutation);
        } catch (ClanRefusal refusal) {
            return ClanReply.refused(refusal.getMessage());
        } catch (SQLException | RuntimeException ex) {
            LOG.log(System.Logger.Level.ERROR, "Failed to apply " + mutation.getOp() + " to clan " + mutation.getClan(), ex);
            return ClanReply.refused("The clan store failed");
        }

        if (applied.isRepeat()) {
            // Announced when it was applied. A server that missed that hears of it by the gap in the numbers.
            return ClanReply.applied(applied.getSequence(), applied.getValue());
        }
        final ClanChange change;
        if (mutation.getOp() == ClanOp.ENERGY_DRAIN) {
            change = new ClanChange(applied.getSequence(), mutation.getOp(),
                    List.copyOf(ClanDrains.decode(applied.getValue()).keySet()), applied.getValue());
        } else if (mutation.getOther() != null) {
            change = new ClanChange(applied.getSequence(), mutation.getOp(),
                    List.of(mutation.getClan(), mutation.getOther()));
        } else {
            change = new ClanChange(applied.getSequence(), mutation.getOp(), List.of(mutation.getClan()));
        }
        final NetworkEnvelope announcement = new NetworkEnvelope(ClanTopics.CHANGED, origin, null, false,
                change.toPayload());
        nats.publish(Subjects.bus(prefix, ClanTopics.CHANGED), codec.encode(announcement));
        return ClanReply.applied(applied.getSequence(), applied.getValue());
    }
}
