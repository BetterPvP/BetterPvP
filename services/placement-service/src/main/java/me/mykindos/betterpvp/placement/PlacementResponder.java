package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import lombok.extern.java.Log;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import me.mykindos.betterpvp.network.protocol.Subjects;
import me.mykindos.betterpvp.service.lease.OwnerLease;
import me.mykindos.betterpvp.service.lease.SoleOwner;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.logging.Level;

/**
 * Answers {@link PlacementMessages#PLACE}, {@link PlacementMessages#RELEASE}, {@link PlacementMessages#ALLOCATE},
 * {@link PlacementMessages#PLACE_ROLE} and {@link PlacementMessages#JOIN} requests on the bus with what the {@link Placer} and {@link JoinRouter} decide.
 */
@Log
public class PlacementResponder implements AutoCloseable {

    private static final List<String> TOPICS = List.of(PlacementMessages.PLACE, PlacementMessages.RELEASE,
            PlacementMessages.ALLOCATE, PlacementMessages.JOIN, PlacementMessages.PLACE_ROLE);

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Connection connection;
    private final Placer placer;
    private final JoinRouter joins;
    private final String origin;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private final SoleOwner owner;
    private Dispatcher dispatcher;
    private String prefix;

    /**
     * @param lease     the lease only one Placement instance holds at a time, since its promises live in memory
     * @param onDeposed runs once another instance holds the lease, after this one has stopped answering
     */
    public PlacementResponder(Connection connection, Placer placer, JoinRouter joins, String origin, OwnerLease lease,
                              Runnable onDeposed) {
        this.connection = connection;
        this.placer = placer;
        this.joins = joins;
        this.origin = origin;
        this.owner = new SoleOwner(lease, timer, this::subscribe, () -> {
            unsubscribe();
            onDeposed.run();
        });
    }

    /** Answers once this instance holds the owner lease, and keeps trying to take it until then. */
    public void start(String prefix) {
        this.prefix = prefix;
        dispatcher = connection.createDispatcher(this::onMessage);
        owner.start();
    }

    public boolean isAnswering() {
        return owner.isServing();
    }

    private void subscribe() {
        for (String topic : TOPICS) {
            dispatcher.subscribe(Subjects.bus(prefix, topic), "placement");
        }
    }

    private void unsubscribe() {
        for (String topic : TOPICS) {
            dispatcher.unsubscribe(Subjects.bus(prefix, topic));
        }
    }

    @Override
    public void close() {
        if (dispatcher != null && connection.getStatus() != Connection.Status.CLOSED) {
            connection.closeDispatcher(dispatcher);
        }
        owner.close();
        timer.shutdown();
        executor.shutdown();
    }

    private void onMessage(Message message) {
        final String replyTo = message.getReplyTo();
        if (replyTo == null) {
            return;
        }
        if (!owner.answering()) {
            // A stale lease may be another instance's by now, so renew it rather than answer from what this one holds
            timer.execute(owner::keep);
            return;
        }

        // Deciding can mean a round trip to Kubernetes, which must not hold up the next request.
        executor.execute(() -> {
            try {
                final NetworkEnvelope request = codec.decode(message.getData());
                if (request.isReply()) {
                    return;
                }
                connection.publish(replyTo, codec.encode(answer(request)));
            } catch (Exception exception) {
                log.log(Level.WARNING, "Could not answer a placement request on " + message.getSubject(), exception);
            }
        });
    }

    private NetworkEnvelope answer(NetworkEnvelope request) {
        final Map<String, String> asked = request.getPayload();
        final Map<String, String> reply = new HashMap<>();

        final String siteId = asked.get(PlacementMessages.SITE);
        final String player = asked.get(PlacementMessages.PLAYER);
        if (PlacementMessages.ALLOCATE.equals(request.getTopic())) {
            describe(reply, placer.allocate(asked.getOrDefault(PlacementMessages.SERVER, "")));
        } else if (PlacementMessages.PLACE_ROLE.equals(request.getTopic())) {
            describe(reply, placer.placeOnRole(asked.getOrDefault(PlacementMessages.ROLE, ""),
                    asked.getOrDefault(PlacementMessages.ASKER, "")));
        } else if (PlacementMessages.JOIN.equals(request.getTopic())) {
            if (player == null) {
                reply.put(PlacementMessages.OUTCOME, PlacementMessages.UNAVAILABLE);
                reply.put(PlacementMessages.REASON, "no player was named");
            } else {
                final JoinDecision joined = joins.join(UUID.fromString(player));
                reply.put(PlacementMessages.SITE, joined.getSite());
                describe(reply, joined.getPlacement());
            }
        } else if (siteId != null && PlacementMessages.RELEASE.equals(request.getTopic())) {
            placer.release(siteId, Long.parseLong(asked.getOrDefault(PlacementMessages.OWNER, "0")),
                    asked.getOrDefault(PlacementMessages.SERVER, ""));
            reply.put(PlacementMessages.OUTCOME, PlacementMessages.RELEASED);
        } else if (siteId == null) {
            reply.put(PlacementMessages.OUTCOME, PlacementMessages.UNAVAILABLE);
            reply.put(PlacementMessages.REASON, "no site was named");
        } else {
            describe(reply, placer.place(siteId,
                    Long.parseLong(asked.getOrDefault(PlacementMessages.OWNER, "0")),
                    Boolean.parseBoolean(asked.get(PlacementMessages.OWNED))));
        }

        return new NetworkEnvelope(request.getTopic(), origin, request.getCorrelationId(), true, reply);
    }

    private void describe(Map<String, String> reply, PlacementDecision decision) {
        reply.put(PlacementMessages.OUTCOME, decision.getOutcome());
        if (decision.getServer() != null) {
            reply.put(PlacementMessages.SERVER, decision.getServer());
        }
        if (decision.getReason() != null) {
            reply.put(PlacementMessages.REASON, decision.getReason());
        }
    }
}
