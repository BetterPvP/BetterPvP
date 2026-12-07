package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanPillageStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.clans.protocol.ClanCounters;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Writes straight to Postgres from this server, for a network of one server where nothing else writes clans. */
@Singleton
public class LocalClanWriter implements ClanWriter {

    private final ClanRepository repository;
    private final ClanMemberStore members;
    private final ClanRelationStore relations;
    private final ClanTerritoryStore territories;
    private final ClanPillageStore pillageStore;
    private final Provider<CampPermissions> campPermissions;

    @Inject
    LocalClanWriter(@NotNull ClanRepository repository, @NotNull ClanMemberStore members,
                    @NotNull ClanRelationStore relations, @NotNull ClanTerritoryStore territories,
                    @NotNull ClanPillageStore pillageStore,
                    @NotNull Provider<CampPermissions> campPermissions) {
        this.repository = repository;
        this.members = members;
        this.relations = relations;
        this.territories = territories;
        this.pillageStore = pillageStore;
        this.campPermissions = campPermissions;
    }

    @Override
    public @NotNull CompletableFuture<Boolean> create(@NotNull Clan clan) {
        repository.save(clan);
        return CompletableFuture.completedFuture(true);
    }

    @Override
    public void disband(@NotNull Clan clan, @Nullable UUID actor) {
        repository.delete(clan);
    }

    @Override
    public void rename(@NotNull Clan clan, @Nullable UUID actor) {
        repository.updateClanName(clan);
    }

    @Override
    public void addMember(@NotNull Clan clan, @NotNull ClanMember member) {
        members.saveClanMember(clan, member);
    }

    @Override
    public void removeMember(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor) {
        members.deleteClanMember(clan, member);
    }

    @Override
    public void promote(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor) {
        members.updateClanMemberRank(clan, member);
    }

    @Override
    public void demote(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor) {
        members.updateClanMemberRank(clan, member);
    }

    @Override
    public void transferLeadership(@NotNull Clan clan, @NotNull ClanMember leader, @NotNull ClanMember heir) {
        members.updateClanMemberRank(clan, leader);
        members.updateClanMemberRank(clan, heir);
    }

    @Override
    public void ally(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        relations.saveClanAlliance(clan, new ClanAlliance(other, false));
        relations.saveClanAlliance(other, new ClanAlliance(clan, false));
    }

    @Override
    public void removeAlliance(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        relations.deleteClanAlliance(clan, new ClanAlliance(other, false));
        relations.deleteClanAlliance(other, new ClanAlliance(clan, false));
    }

    @Override
    public void setTrust(@NotNull Clan clan, @NotNull Clan other, boolean trusted, @Nullable UUID actor) {
        relations.saveTrust(clan, new ClanAlliance(other, trusted));
        relations.saveTrust(other, new ClanAlliance(clan, trusted));
    }

    @Override
    public void enemy(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        relations.saveClanEnemy(clan, new ClanEnemy(other, 0));
        relations.saveClanEnemy(other, new ClanEnemy(clan, 0));
    }

    @Override
    public void removeEnemy(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor) {
        relations.deleteClanEnemy(clan, new ClanEnemy(other, 0));
        relations.deleteClanEnemy(other, new ClanEnemy(clan, 0));
    }

    @Override
    public void setCampPermission(long clanId, @NotNull CampGrant grant) {
        campPermissions.get().apply(clanId, grant);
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
    public @NotNull CompletableFuture<OptionalInt> drainEnergy(@NotNull Clan clan, long period) {
        final int left = clan.getEnergy() - ClanCounters.energyDrain(clan.getTerritory().size());
        clan.setEnergy(left);
        return CompletableFuture.completedFuture(OptionalInt.of(left));
    }

    @Override
    public void flushProperties(boolean async) {
        repository.processPropertyUpdates(async);
    }

    @Override
    public void setCore(@NotNull Clan clan, @Nullable UUID actor) {
        repository.updateClanCore(clan);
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
    }

    @Override
    public void unclaim(@NotNull Clan clan, @NotNull String chunk, @Nullable UUID actor) {
        territories.deleteClanTerritory(clan, chunk);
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

    @Override
    public @NotNull CompletableFuture<Boolean> pillage(@NotNull Pillage pillage) {
        relations.deleteClanEnemy(pillage.getPillager(), new ClanEnemy(pillage.getPillaged(), 0));
        relations.deleteClanEnemy(pillage.getPillaged(), new ClanEnemy(pillage.getPillager(), 0));
        pillageStore.savePillage(pillage);
        return CompletableFuture.completedFuture(true);
    }
}
