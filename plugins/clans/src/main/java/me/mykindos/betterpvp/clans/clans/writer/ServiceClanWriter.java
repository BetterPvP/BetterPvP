package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.clans.protocol.ClanRanks;
import me.mykindos.betterpvp.clans.protocol.ClanReply;
import me.mykindos.betterpvp.clans.protocol.ClanTopics;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends every clan write to the Clans service, the network's only writer of clans.
 * <p>
 * The caller's in-memory change shows on this server straight away. The service applies writes in the order it
 * receives them and announces each one, and every server, this one included, re-reads the clans it names through
 * {@link ClanChangeFeed}. A write the service refuses, or never answers, is undone the same way: the clans are re-read
 * and this server's copy goes back to what is stored.
 * <p>
 * Property writes for a clan are gathered for a few ticks and sent together. A clan's balance is never sent: the
 * ledger keeps it. The service records each op's clan event, and this server records the events that are not ops.
 */
@CustomLog
@Singleton
public class ServiceClanWriter implements ClanWriter {

    private final Clans clans;
    private final MessageBus bus;
    private final ClanChangeFeed feed;
    private final ClanRepository repository;
    private final ClanEventStore events;
    private final Map<Long, Map<String, String>> queuedProperties = new ConcurrentHashMap<>();
    private final Map<Long, Map<String, BigDecimal>> queuedAmounts = new ConcurrentHashMap<>();

    @Inject
    ServiceClanWriter(@NotNull Clans clans, @NotNull MessageBus bus, @NotNull ClanChangeFeed feed,
                      @NotNull ClanRepository repository, @NotNull ClanEventStore events) {
        this.clans = clans;
        this.bus = bus;
        this.feed = feed;
        this.repository = repository;
        this.events = events;
        bus.subscribe(ClanTopics.CHANGED, feed::onChange);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> create(@NotNull Clan clan) {
        final ClanMutation.ClanMutationBuilder mutation = mutation(ClanOp.CREATE, clan)
                .name(clan.getName())
                .realm(Core.getCurrentRealm().getId());
        clan.getMembers().stream()
                .filter(member -> member.getRank() == ClanMember.MemberRank.LEADER)
                .findFirst()
                .ifPresent(leader -> mutation.member(leader.getUuid()));
        // A refused create made nothing, so there is nothing to read back and nothing was disbanded
        return send(mutation.build(), false).thenApply(reply -> {
            if (!reply.isApplied()) {
                repository.forgetQueuedProperties(clan);
                queuedProperties.remove(clan.getId());
                feed.forgetUnmade(clan);
            }
            return reply.isApplied();
        });
    }

    @Override
    public void disband(@NotNull Clan clan, @Nullable UUID actor) {
        repository.forgetQueuedProperties(clan);
        queuedProperties.remove(clan.getId());
        queuedAmounts.remove(clan.getId());
        send(mutation(ClanOp.DISBAND, clan).actor(actor).build());
    }

    @Override
    public void rename(@NotNull Clan clan, @Nullable UUID actor) {
        send(mutation(ClanOp.RENAME, clan).name(clan.getName()).actor(actor).build());
    }

    @Override
    public void addMember(@NotNull Clan clan, @NotNull ClanMember member) {
        feed.expectJoin(clan.getId(), member);
        send(mutation(ClanOp.MEMBER_ADD, clan).member(member.getUuid()).rank(member.getRank().name()).build(),
                () -> feed.settle(clan.getId(), member.getUuid()));
    }

    @Override
    public void removeMember(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor) {
        feed.expectLeave(clan.getId(), member.getUuid());
        send(mutation(ClanOp.MEMBER_REMOVE, clan).member(member.getUuid()).actor(actor).build(),
                () -> feed.settle(clan.getId(), member.getUuid()));
    }

    @Override
    public void promote(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor) {
        // Sent with the rank the issuer saw, so two promotions from it raise the member once
        send(mutation(ClanOp.MEMBER_PROMOTE, clan).member(member.getUuid())
                .rank(ClanRanks.step(member.getRank().name(), -1)).actor(actor).build());
    }

    @Override
    public void demote(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor) {
        send(mutation(ClanOp.MEMBER_DEMOTE, clan).member(member.getUuid())
                .rank(ClanRanks.step(member.getRank().name(), 1)).actor(actor).build());
    }

    @Override
    public void transferLeadership(@NotNull Clan clan, @NotNull ClanMember leader, @NotNull ClanMember heir) {
        send(mutation(ClanOp.LEADER_TRANSFER, clan).member(heir.getUuid()).value(leader.getUuid().toString())
                .actor(leader.getUuid()).build());
    }

    @Override
    public void ally(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        send(mutation(ClanOp.ALLY, clan).other(other.getId()).actor(actor).build());
    }

    @Override
    public void removeAlliance(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        send(mutation(ClanOp.UNALLY, clan).other(other.getId()).actor(actor).build());
    }

    @Override
    public void setTrust(@NotNull Clan clan, @NotNull Clan other, boolean trusted, @Nullable UUID actor) {
        send(mutation(ClanOp.TRUST, clan).other(other.getId()).flag(trusted).actor(actor).build());
    }

    @Override
    public void enemy(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        send(mutation(ClanOp.ENEMY, clan).other(other.getId()).actor(actor).build());
    }

    @Override
    public void removeEnemy(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        send(mutation(ClanOp.UNENEMY, clan).other(other.getId()).actor(actor).build());
    }

    @Override
    public void setCampPermission(long clanId, @NotNull CampGrant grant) {
        send(ClanMutation.builder()
                .op(ClanOp.CAMP_PERMISSION)
                .clan(clanId)
                .scope(grant.getScope().name())
                .rank(grant.getRank() == null ? null : grant.getRank().name())
                .action(grant.getAction())
                .flag(grant.isAllowed())
                .build());
    }

    @Override
    public void saveProperty(@NotNull Clan clan, @NotNull String property, @NotNull Object value) {
        if (property.equals(ClanProperty.BALANCE.name())) {
            return;
        }
        final boolean first = nothingQueued();
        queuedProperties.computeIfAbsent(clan.getId(), id -> new ConcurrentHashMap<>()).put(property, value.toString());
        scheduleFlush(first);
    }

    @Override
    public void addToProperty(@NotNull Clan clan, @NotNull String property, @NotNull BigDecimal amount) {
        final boolean first = nothingQueued();
        queuedAmounts.computeIfAbsent(clan.getId(), id -> new ConcurrentHashMap<>()).merge(property, amount,
                BigDecimal::add);
        scheduleFlush(first);
    }

    @Override
    public @NotNull CompletableFuture<OptionalInt> drainEnergy(@NotNull Clan clan, long period) {
        final ClanMutation drain = mutation(ClanOp.ENERGY_DRAIN, clan).value(Long.toString(period)).build();
        // Every server asks and all but one are refused, so a refusal here is the usual answer, not a failed write.
        return bus.request(BusMessage.of(ClanTopics.MUTATE, drain.toPayload()), Duration.ofSeconds(3))
                .handle((replies, error) -> {
                    if (error != null || replies.isEmpty()) {
                        return OptionalInt.empty();
                    }
                    final ClanReply reply = ClanReply.fromPayload(replies.getFirst().getPayload());
                    return reply.isApplied() && reply.getValue() != null
                            ? OptionalInt.of(Integer.parseInt(reply.getValue()))
                            : OptionalInt.empty();
                });
    }

    private boolean nothingQueued() {
        return queuedProperties.isEmpty() && queuedAmounts.isEmpty();
    }

    private void scheduleFlush(boolean first) {
        if (first && clans.isEnabled()) {
            UtilServer.runTaskLater(clans, () -> flushProperties(true), 5L);
        }
    }

    @Override
    public void flushProperties(boolean async) {
        for (Long clanId : List.copyOf(queuedProperties.keySet())) {
            final Map<String, String> properties = queuedProperties.remove(clanId);
            if (properties != null && !properties.isEmpty()) {
                send(ClanMutation.builder().op(ClanOp.PROPERTIES).clan(clanId).properties(Map.copyOf(properties))
                        .build());
            }
        }
        for (Long clanId : List.copyOf(queuedAmounts.keySet())) {
            final Map<String, BigDecimal> amounts = queuedAmounts.remove(clanId);
            if (amounts != null && !amounts.isEmpty()) {
                final Map<String, String> added = new HashMap<>();
                amounts.forEach((property, amount) -> added.put(property, amount.toPlainString()));
                send(ClanMutation.builder().op(ClanOp.PROPERTIES_ADD).clan(clanId).properties(Map.copyOf(added))
                        .build());
            }
        }
    }

    @Override
    public void setCore(@NotNull Clan clan, @Nullable UUID actor) {
        send(mutation(ClanOp.CORE, clan).value(ClanRepository.encodeHome(clan)).actor(actor).build());
    }

    @Override
    public void setBanner(@NotNull Clan clan) {
        send(mutation(ClanOp.BANNER, clan).value(ClanRepository.encodeBanner(clan)).build());
    }

    @Override
    public @NotNull CompletableFuture<Void> saveVault(@NotNull Clan clan) {
        return send(mutation(ClanOp.VAULT, clan).value(clan.getCore().getVault().serialize()).build())
                .thenApply(reply -> null);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveMailbox(@NotNull Clan clan) {
        return send(mutation(ClanOp.MAILBOX, clan).value(clan.getCore().getMailbox().serialize()).build())
                .thenApply(reply -> null);
    }

    @Override
    public void claim(@NotNull Clan clan, @NotNull String chunk, @Nullable UUID actor) {
        send(mutation(ClanOp.CLAIM, clan).value(chunk).actor(actor).build());
    }

    @Override
    public void unclaim(@NotNull Clan clan, @NotNull String chunk, @Nullable UUID actor) {
        send(mutation(ClanOp.UNCLAIM, clan).value(chunk).actor(actor).build());
    }

    @Override
    public void setDominance(@NotNull IClan clan, @NotNull ClanEnemy enemy) {
        send(ClanMutation.builder().op(ClanOp.DOMINANCE).clan(clan.getId())
                .other(enemy.getClan().getId())
                .value(Integer.toString((int) enemy.getDominance()))
                .build());
    }

    /** Sent as the kill's worth rather than either side's result, so kills on two servers at once both count. */
    @Override
    public void killDominance(@NotNull IClan killer, @NotNull ClanEnemy killerEnemy, @NotNull IClan killed,
                              @NotNull ClanEnemy killedEnemy, double amount) {
        send(ClanMutation.builder().op(ClanOp.DOMINANCE_KILL).clan(killer.getId())
                .other(killed.getId())
                .value(Double.toString(amount))
                .build());
    }

    @Override
    public @NotNull CompletableFuture<Boolean> pillage(@NotNull Pillage pillage) {
        return send(ClanMutation.builder().op(ClanOp.PILLAGE).clan(pillage.getPillager().getId())
                .other(pillage.getPillaged().getId())
                .value(Long.toString(pillage.getPillageFinishTime()))
                .build())
                .thenApply(ClanReply::isApplied);
    }

    @Override
    public void record(@NotNull ClanEventEntry event) {
        events.record(event);
    }

    private static @NotNull ClanMutation.ClanMutationBuilder mutation(@NotNull ClanOp op, @NotNull Clan clan) {
        return ClanMutation.builder().op(op).clan(clan.getId());
    }

    /** Completes with the service's answer. A write it refused is undone by reading the clans it touched again. */
    private @NotNull CompletableFuture<ClanReply> send(@NotNull ClanMutation mutation) {
        return send(mutation, () -> {
        }, true);
    }

    /** @param answered runs once the service answered, or did not in time, before a refused write is re-read */
    private @NotNull CompletableFuture<ClanReply> send(@NotNull ClanMutation mutation, @NotNull Runnable answered) {
        return send(mutation, answered, true);
    }

    /** @param rereadOnRefusal whether a refused write is undone by reading the clans it touched again */
    private @NotNull CompletableFuture<ClanReply> send(@NotNull ClanMutation mutation, boolean rereadOnRefusal) {
        return send(mutation, () -> {
        }, rereadOnRefusal);
    }

    private @NotNull CompletableFuture<ClanReply> send(@NotNull ClanMutation mutation, @NotNull Runnable answered,
                                                       boolean rereadOnRefusal) {
        final List<Long> affected = mutation.getOther() == null
                ? List.of(mutation.getClan())
                : List.of(mutation.getClan(), mutation.getOther());

        return bus.request(BusMessage.of(ClanTopics.MUTATE, mutation.toPayload()), Duration.ofSeconds(3))
                .handle((replies, error) -> {
                    final ClanReply reply = error != null || replies.isEmpty()
                            ? ClanReply.refused("The Clans service did not answer")
                            : ClanReply.fromPayload(replies.getFirst().getPayload());
                    answered.run();
                    if (!reply.isApplied()) {
                        log.warn("The Clans service did not apply {} to clan {}: {}", mutation.getOp(),
                                mutation.getClan(), reply.getError()).submit();
                        if (rereadOnRefusal) {
                            feed.refresh(affected, ClanChangeFeed.partsOf(mutation.getOp()));
                        }
                    }
                    return reply;
                });
    }
}
