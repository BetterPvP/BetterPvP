package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.protocol.ClanDrains;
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

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends every clan write to the Clans service, the network's only writer of clans.
 * <p>
 * The caller's in-memory change shows on this server straight away. The service applies writes in the order it
 * receives them and announces each one, and every server, this one included, re-reads the clans it names through
 * {@link ClanChangeFeed}. A write the service refuses, or does not answer in time, is undone the same way: the clans are
 * re-read and this server's copy goes back to what is stored, whether or not the unanswered write was applied.
 * <p>
 * Property writes for a clan are gathered for a few ticks and sent together. A clan's balance is never sent: the
 * ledger keeps it.
 */
@CustomLog
@Singleton
public class ServiceClanWriter implements ClanWriter {

    private final Clans clans;
    private final MessageBus bus;
    private final ClanChangeFeed feed;
    private final ClanRepository repository;
    private final Map<Long, Map<String, String>> queuedProperties = new ConcurrentHashMap<>();
    private final Map<Long, Map<String, BigDecimal>> queuedAmounts = new ConcurrentHashMap<>();

    @Inject
    ServiceClanWriter(@NotNull Clans clans, @NotNull MessageBus bus, @NotNull ClanChangeFeed feed,
                      @NotNull ClanRepository repository) {
        this.clans = clans;
        this.bus = bus;
        this.feed = feed;
        this.repository = repository;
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
        // A refused create made nothing, so there is nothing to read back and nothing was disbanded. An unanswered one
        // may have been made, which only Postgres can tell.
        return send(mutation.build(), false)
                .thenCompose(answer -> answer.isPresent()
                        ? CompletableFuture.completedFuture(answer.get().isApplied())
                        : feed.isStored(clan.getId()))
                .thenApply(made -> {
                    if (!made) {
                        repository.forgetQueuedProperties(clan);
                        queuedProperties.remove(clan.getId());
                        feed.forgetUnmade(clan);
                    }
                    return made;
                });
    }

    @Override
    public void disband(@NotNull Clan clan) {
        repository.forgetQueuedProperties(clan);
        queuedProperties.remove(clan.getId());
        queuedAmounts.remove(clan.getId());
        send(mutation(ClanOp.DISBAND, clan).build());
    }

    @Override
    public void rename(@NotNull Clan clan) {
        send(mutation(ClanOp.RENAME, clan).name(clan.getName()).build());
    }

    @Override
    public void addMember(@NotNull Clan clan, @NotNull ClanMember member) {
        feed.expectJoin(clan.getId(), member);
        send(mutation(ClanOp.MEMBER_ADD, clan).member(member.getUuid()).rank(member.getRank().name()).build(),
                () -> feed.settle(clan.getId(), member.getUuid()));
    }

    @Override
    public void removeMember(@NotNull Clan clan, @NotNull ClanMember member) {
        feed.expectLeave(clan.getId(), member.getUuid());
        send(mutation(ClanOp.MEMBER_REMOVE, clan).member(member.getUuid()).build(),
                () -> feed.settle(clan.getId(), member.getUuid()));
    }

    @Override
    public void promote(@NotNull Clan clan, @NotNull ClanMember member) {
        // Sent with the rank the issuer saw, so two promotions from it raise the member once
        send(mutation(ClanOp.MEMBER_PROMOTE, clan).member(member.getUuid())
                .rank(ClanRanks.step(member.getRank().name(), -1)).build());
    }

    @Override
    public void demote(@NotNull Clan clan, @NotNull ClanMember member) {
        send(mutation(ClanOp.MEMBER_DEMOTE, clan).member(member.getUuid())
                .rank(ClanRanks.step(member.getRank().name(), 1)).build());
    }

    @Override
    public void transferLeadership(@NotNull Clan clan, @NotNull ClanMember leader, @NotNull ClanMember heir) {
        send(mutation(ClanOp.LEADER_TRANSFER, clan).member(heir.getUuid()).value(leader.getUuid().toString()).build());
    }

    @Override
    public void ally(@NotNull Clan clan, @NotNull Clan other) {
        send(mutation(ClanOp.ALLY, clan).other(other.getId()).build());
    }

    @Override
    public void removeAlliance(@NotNull Clan clan, @NotNull Clan other) {
        send(mutation(ClanOp.UNALLY, clan).other(other.getId()).build());
    }

    @Override
    public void setTrust(@NotNull Clan clan, @NotNull Clan other, boolean trusted) {
        send(mutation(ClanOp.TRUST, clan).other(other.getId()).flag(trusted).build());
    }

    @Override
    public void enemy(@NotNull Clan clan, @NotNull Clan other) {
        send(mutation(ClanOp.ENEMY, clan).other(other.getId()).build());
    }

    @Override
    public void removeEnemy(@NotNull Clan clan, @NotNull Clan other) {
        send(mutation(ClanOp.UNENEMY, clan).other(other.getId()).build());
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
    public @NotNull CompletableFuture<List<CampGrant>> campGrants(long clanId) {
        return CompletableFuture.supplyAsync(() -> repository.getCampGrants(clanId));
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
    public @NotNull CompletableFuture<Map<Long, Integer>> drainEnergy(@NotNull Collection<Clan> clans, long period) {
        if (clans.isEmpty()) {
            return CompletableFuture.completedFuture(Map.of());
        }
        final ClanMutation drain = ClanMutation.builder()
                .op(ClanOp.ENERGY_DRAIN)
                .clans(clans.stream().map(Clan::getId).toList())
                .value(Long.toString(period))
                .build();
        // Every server asks and all but one are refused, so a refusal here is the usual answer, not a failed write.
        return bus.ask(BusMessage.of(ClanTopics.MUTATE, drain.toPayload()), Duration.ofSeconds(3))
                .handle((answer, error) -> {
                    if (error != null || answer.isEmpty()) {
                        return Map.of();
                    }
                    final ClanReply reply = ClanReply.fromPayload(answer.get().getPayload());
                    return reply.isApplied() ? ClanDrains.decode(reply.getValue()) : Map.of();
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
    public void setCore(@NotNull Clan clan) {
        send(mutation(ClanOp.CORE, clan).value(ClanRepository.encodeHome(clan)).build());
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
        // Fails unless the service stored it, so a delivery into the mailbox can be tried again
        return send(mutation(ClanOp.MAILBOX, clan).value(clan.getCore().getMailbox().serialize()).build())
                .thenApply(reply -> {
                    if (reply.map(ClanReply::isApplied).orElse(false)) {
                        return null;
                    }
                    throw new CompletionException(new IllegalStateException(
                            "The Clans service did not store clan " + clan.getId() + "'s mailbox"));
                });
    }

    @Override
    public void claim(@NotNull Clan clan, @NotNull String chunk) {
        send(mutation(ClanOp.CLAIM, clan).value(chunk).build());
    }

    @Override
    public void unclaim(@NotNull Clan clan, @NotNull String chunk) {
        send(mutation(ClanOp.UNCLAIM, clan).value(chunk).build());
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

    /** An unanswered request started the pillage only if Postgres holds one ending when this one asked. */
    @Override
    public @NotNull CompletableFuture<Boolean> pillage(@NotNull Pillage pillage) {
        final long pillager = pillage.getPillager().getId();
        final long pillaged = pillage.getPillaged().getId();
        final long finish = pillage.getPillageFinishTime();
        return send(ClanMutation.builder().op(ClanOp.PILLAGE).clan(pillager)
                .other(pillaged)
                .value(Long.toString(finish))
                .build())
                .thenCompose(answer -> answer.isPresent()
                        ? CompletableFuture.completedFuture(answer.get().isApplied())
                        : feed.isPillageStored(pillager, pillaged, finish));
    }

    private static @NotNull ClanMutation.ClanMutationBuilder mutation(@NotNull ClanOp op, @NotNull Clan clan) {
        return ClanMutation.builder().op(op).clan(clan.getId());
    }

    /**
     * Completes with the service's answer, or empty when none came in time. A write it refused, or did not answer, is
     * undone by reading the clans it touched again.
     */
    private @NotNull CompletableFuture<Optional<ClanReply>> send(@NotNull ClanMutation mutation) {
        return send(mutation, () -> {
        }, true);
    }

    /** @param answered runs once the service answered, or did not in time, before an unapplied write is re-read */
    private @NotNull CompletableFuture<Optional<ClanReply>> send(@NotNull ClanMutation mutation,
                                                                 @NotNull Runnable answered) {
        return send(mutation, answered, true);
    }

    /** @param reread whether a write the service refused or did not answer is undone by reading its clans again */
    private @NotNull CompletableFuture<Optional<ClanReply>> send(@NotNull ClanMutation mutation, boolean reread) {
        return send(mutation, () -> {
        }, reread);
    }

    private @NotNull CompletableFuture<Optional<ClanReply>> send(@NotNull ClanMutation mutation,
                                                                 @NotNull Runnable answered, boolean reread) {
        final List<Long> affected = mutation.getOther() == null
                ? List.of(mutation.getClan())
                : List.of(mutation.getClan(), mutation.getOther());

        return bus.ask(BusMessage.of(ClanTopics.MUTATE, mutation.toPayload()), Duration.ofSeconds(3))
                .handle((message, error) -> {
                    final Optional<ClanReply> answer = error != null
                            ? Optional.empty()
                            : message.map(reply -> ClanReply.fromPayload(reply.getPayload()));
                    answered.run();
                    if (answer.isEmpty()) {
                        log.warn("The Clans service did not answer {} to clan {} in time", mutation.getOp(),
                                mutation.getClan()).submit();
                    } else if (!answer.get().isApplied()) {
                        log.warn("The Clans service did not apply {} to clan {}: {}", mutation.getOp(),
                                mutation.getClan(), answer.get().getError()).submit();
                    }
                    if (reread && answer.map(reply -> !reply.isApplied()).orElse(true)) {
                        feed.refresh(affected, ClanChangeFeed.partsOf(mutation.getOp()));
                    }
                    return answer;
                });
    }
}
