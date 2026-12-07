package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.pillage.PillageHandler;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanPillageStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.clans.protocol.ClanCounters;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Writes straight to Postgres from this server, for a network of one server where nothing else writes clans. It records
 * each change's clan event too, the same events the Clans service records for its ops.
 */
@Singleton
public class LocalClanWriter implements ClanWriter {

    private final ClanRepository repository;
    private final ClanMemberStore members;
    private final ClanRelationStore relations;
    private final ClanTerritoryStore territories;
    private final ClanPillageStore pillageStore;
    private final Provider<CampPermissions> campPermissions;
    private final PillageHandler pillages;
    /** The pillages this writer started, by pillager and pillaged id. Each ends as its finish time passes. */
    private final Map<List<Long>, Pillage> started = new HashMap<>();
    private final ClanEventStore events;

    @Inject
    LocalClanWriter(@NotNull ClanRepository repository, @NotNull ClanMemberStore members,
                    @NotNull ClanRelationStore relations, @NotNull ClanTerritoryStore territories,
                    @NotNull ClanPillageStore pillageStore,
                    @NotNull Provider<CampPermissions> campPermissions, @NotNull PillageHandler pillages,
                    @NotNull ClanEventStore events) {
        this.repository = repository;
        this.members = members;
        this.relations = relations;
        this.territories = territories;
        this.pillageStore = pillageStore;
        this.campPermissions = campPermissions;
        this.pillages = pillages;
        this.events = events;
    }

    @Override
    public @NotNull CompletableFuture<Boolean> create(@NotNull Clan clan) {
        repository.save(clan);
        final ClanMember leader = clan.getLeader().orElse(null);
        events.record(ClanEventEntry.of(ClanEventType.CREATE, clan, leader == null ? null : leader.getUuid())
                .rank(leader == null ? null : leader.getRank().name()).build());
        return CompletableFuture.completedFuture(true);
    }

    @Override
    public void disband(@NotNull Clan clan, @Nullable UUID actor) {
        repository.delete(clan);
        events.record(ClanEventEntry.of(ClanEventType.DISBAND, clan, actor).build());
    }

    @Override
    public void rename(@NotNull Clan clan, @Nullable UUID actor) {
        repository.updateClanName(clan);
        events.record(ClanEventEntry.of(ClanEventType.RENAME, clan, actor).build());
    }

    @Override
    public void addMember(@NotNull Clan clan, @NotNull ClanMember member) {
        members.saveClanMember(clan, member);
        events.record(ClanEventEntry.of(ClanEventType.JOIN, clan, member.getUuid()).rank(member.getRank().name()).build());
    }

    @Override
    public void removeMember(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor) {
        members.deleteClanMember(clan, member);
        final boolean left = actor == null || actor.equals(member.getUuid());
        events.record(left
                ? ClanEventEntry.of(ClanEventType.LEAVE, clan, member.getUuid()).build()
                : ClanEventEntry.of(ClanEventType.KICK, clan, actor).targetMember(member.getUuid()).build());
    }

    @Override
    public void promote(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor) {
        members.updateClanMemberRank(clan, member);
        recordRank(ClanEventType.PROMOTE, clan, member, actor);
    }

    @Override
    public void demote(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor) {
        members.updateClanMemberRank(clan, member);
        recordRank(ClanEventType.DEMOTE, clan, member, actor);
    }

    @Override
    public void transferLeadership(@NotNull Clan clan, @NotNull ClanMember leader, @NotNull ClanMember heir) {
        members.updateClanMemberRank(clan, leader);
        members.updateClanMemberRank(clan, heir);
        recordRank(ClanEventType.LEADER_TRANSFER, clan, heir, leader.getUuid());
    }

    private void recordRank(@NotNull ClanEventType type, @NotNull Clan clan, @NotNull ClanMember member,
                            @Nullable UUID actor) {
        events.record(ClanEventEntry.of(type, clan, actor).targetMember(member.getUuid()).rank(member.getRank().name())
                .build());
    }

    @Override
    public void ally(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        relations.saveClanAlliance(clan, new ClanAlliance(other, false));
        relations.saveClanAlliance(other, new ClanAlliance(clan, false));
        events.record(ClanEventEntry.of(ClanEventType.ALLIANCE_ACCEPT, clan, actor).toward(other).build());
    }

    @Override
    public void removeAlliance(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        relations.deleteClanAlliance(clan, new ClanAlliance(other, false));
        relations.deleteClanAlliance(other, new ClanAlliance(clan, false));
        events.record(ClanEventEntry.of(ClanEventType.ALLIANCE_REMOVE, clan, actor).toward(other).build());
    }

    @Override
    public void setTrust(@NotNull Clan clan, @NotNull Clan other, boolean trusted, @Nullable UUID actor) {
        relations.saveTrust(clan, new ClanAlliance(other, trusted));
        relations.saveTrust(other, new ClanAlliance(clan, trusted));
        events.record(ClanEventEntry.of(trusted ? ClanEventType.TRUST_ACCEPT : ClanEventType.TRUST_REMOVE, clan, actor)
                .toward(other).build());
    }

    @Override
    public void enemy(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        relations.saveClanEnemy(clan, new ClanEnemy(other, 0));
        relations.saveClanEnemy(other, new ClanEnemy(clan, 0));
        events.record(ClanEventEntry.of(ClanEventType.ENEMY, clan, actor).toward(other).build());
    }

    @Override
    public void removeEnemy(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        relations.deleteClanEnemy(clan, new ClanEnemy(other, 0));
        relations.deleteClanEnemy(other, new ClanEnemy(clan, 0));
        events.record(ClanEventEntry.of(ClanEventType.NEUTRAL_ACCEPT, clan, actor).toward(other).build());
    }

    @Override
    public void setCampPermission(long clanId, @NotNull CampGrant grant) {
        // The only server, so there is no host to race and the grant is written wherever the camp is
        campPermissions.get().applyAndWrite(clanId, grant);
    }

    @Override
    public void saveProperty(@NotNull Clan clan, @NotNull String property, @NotNull Object value) {
        repository.saveProperty(clan, property, value);
    }

    /** Nothing else writes the clan, so the total this server holds is the one to store. */
    @Override
    public void addToProperty(@NotNull Clan clan, @NotNull String property, @NotNull BigDecimal amount) {
        clan.getProperty(property).ifPresent(total -> repository.saveProperty(clan, property, total));
    }

    @Override
    public @NotNull CompletableFuture<Map<Long, Integer>> drainEnergy(@NotNull Collection<Clan> clans, long period) {
        final Map<Long, Integer> drained = new HashMap<>();
        for (Clan clan : clans) {
            final int left = clan.getEnergy() - ClanCounters.energyDrain(clan.getTerritory().size());
            clan.setEnergy(left);
            drained.put(clan.getId(), left);
        }
        return CompletableFuture.completedFuture(drained);
    }

    @Override
    public void flushProperties(boolean async) {
        repository.processPropertyUpdates(async);
    }

    @Override
    public void setCore(@NotNull Clan clan, @Nullable UUID actor) {
        repository.updateClanCore(clan);
        final String home = ClanRepository.encodeHome(clan);
        events.record(ClanEventEntry.of(ClanEventType.SETCORE, clan, actor).location(home.isEmpty() ? null : home).build());
    }

    @Override
    public void setBanner(@NotNull Clan clan) {
        repository.updateClanBanner(clan);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveVault(@NotNull Clan clan) {
        repository.updateClanVault(clan);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveMailbox(@NotNull Clan clan) {
        return repository.updateClanMailbox(clan);
    }

    @Override
    public void claim(@NotNull Clan clan, @NotNull String chunk, @Nullable UUID actor) {
        territories.saveClanTerritory(clan, chunk);
        events.record(ClanEventEntry.of(ClanEventType.CLAIM, clan, actor).chunk(chunk).build());
    }

    @Override
    public void unclaim(@NotNull Clan clan, @NotNull String chunk, @Nullable UUID actor) {
        territories.deleteClanTerritory(clan, chunk);
        events.record(ClanEventEntry.of(ClanEventType.UNCLAIM, clan, actor).chunk(chunk).build());
    }

    @Override
    public void setDominance(@NotNull IClan clan, @NotNull ClanEnemy enemy) {
        relations.updateDominance(clan, enemy);
    }

    @Override
    public void killDominance(@NotNull IClan killer, @NotNull ClanEnemy killerEnemy, @NotNull IClan killed,
                              @NotNull ClanEnemy killedEnemy, double amount) {
        relations.updateDominance(killed, killedEnemy);
        relations.updateDominance(killer, killerEnemy);
    }

    /**
     * Refused while a pillage between the two clans is running, as the Clans service does. The start runs a tick later,
     * so a pillage this writer started is counted as running from the moment it answers.
     */
    @Override
    public @NotNull CompletableFuture<Boolean> pillage(@NotNull Pillage pillage) {
        final List<Long> pair = List.of(pillage.getPillager().getId(), pillage.getPillaged().getId());
        final Pillage running = started.get(pair);
        final long now = System.currentTimeMillis();
        if ((running != null && running.getPillageFinishTime() > now)
                || pillages.isPillaging(pillage.getPillager(), pillage.getPillaged())) {
            return CompletableFuture.completedFuture(false);
        }
        started.put(pair, pillage);
        relations.deleteClanEnemy(pillage.getPillager(), new ClanEnemy(pillage.getPillaged(), 0));
        relations.deleteClanEnemy(pillage.getPillaged(), new ClanEnemy(pillage.getPillager(), 0));
        pillageStore.savePillage(pillage);
        events.record(ClanEventEntry.of(ClanEventType.PILLAGE, pillage.getPillager(), null).toward(pillage.getPillaged())
                .build());
        return CompletableFuture.completedFuture(true);
    }

    @Override
    public void record(@NotNull ClanEventEntry event) {
        events.record(event);
    }
}
