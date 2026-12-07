package me.mykindos.betterpvp.clans.clans.writer;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.protocol.ClanCounters;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The only way a clan is written: its membership, ranks, relations, camp permissions, properties, core, banner,
 * vault, mailbox, territory and dominance. A clan's balance is the ledger's and goes through {@link ClanBank}.
 * <p>
 * Callers change their in-memory {@link Clan} first, then tell the writer. Each method persists
 * what the caller just did. Nothing here sends messages to players or fires events.
 * <p>
 * A change a clan's log shows is recorded as a clan event with it, naming the {@code actor}: the player who made it, or
 * null when no player did. The leader of a new clan, a member who joins and a leader who hands the clan over are the
 * actors of those changes.
 */
public interface ClanWriter {

    /** Starts hearing what the other servers change. A writer that works alone hears nothing. */
    default void start() {
    }

    default void stop() {
    }

    /**
     * Persists a new clan together with the leader already in its member list.
     *
     * @return whether the clan was made. One the service refused, say for a name another server just took, has been
     * let go of here already, as if it never existed.
     */
    @NotNull CompletableFuture<Boolean> create(@NotNull Clan clan);

    void disband(@NotNull Clan clan, @Nullable UUID actor);

    void rename(@NotNull Clan clan, @Nullable UUID actor);

    void addMember(@NotNull Clan clan, @NotNull ClanMember member);

    /** Persists a member leaving, or being kicked when {@code actor} is someone else. */
    void removeMember(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor);

    /** Persists a promotion by one rank, which the caller has already applied to {@code member}. */
    void promote(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor);

    /** Persists a demotion by one rank, which the caller has already applied to {@code member}. */
    void demote(@NotNull Clan clan, @NotNull ClanMember member, @Nullable UUID actor);

    /** Persists the leader handing the clan to {@code heir} as one change, which the caller has already applied. */
    void transferLeadership(@NotNull Clan clan, @NotNull ClanMember leader, @NotNull ClanMember heir);

    /** Persists both sides of a new alliance. */
    void ally(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor);

    void removeAlliance(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor);

    void setTrust(@NotNull Clan clan, @NotNull Clan other, boolean trusted, @Nullable UUID actor);

    /** Persists both sides of a new enmity. */
    void enemy(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor);

    void removeEnemy(@NotNull Clan clan, @NotNull Clan other, @Nullable UUID actor);

    /**
     * Changes one of a camp's permissions. Unlike the other methods, this is the change itself: the in-memory camp is
     * updated by the writer, not the caller.
     */
    void setCampPermission(long clanId, @NotNull CampGrant grant);

    /**
     * The camp permissions stored for a clan apart from its camp record, for the server opening the camp to apply. A
     * writer that keeps them only in the record has none.
     */
    default @NotNull CompletableFuture<List<CampGrant>> campGrants(long clanId) {
        return CompletableFuture.completedFuture(List.of());
    }

    /** Persists a property the clan already holds. Writes may wait for {@link #flushProperties(boolean)}. */
    void saveProperty(@NotNull Clan clan, @NotNull String property, @NotNull Object value);

    /**
     * Persists a change to one of the {@link ClanCounters counters} as the amount
     * this server added, so a change another server made at the same time is kept. Writes may wait for
     * {@link #flushProperties(boolean)}.
     */
    void addToProperty(@NotNull Clan clan, @NotNull String property, @NotNull BigDecimal amount);

    /**
     * Drains the energy of each clan for one drain period, once for the whole network however many servers ask.
     *
     * @return the energy left of each clan this call drained, by clan id. Clans another server drained are left out.
     */
    @NotNull CompletableFuture<Map<Long, Integer>> drainEnergy(@NotNull Collection<Clan> clans, long period);

    /** Writes every property still waiting. */
    void flushProperties(boolean async);

    /** Persists the clan core's position, or that it has none. */
    void setCore(@NotNull Clan clan, @Nullable UUID actor);

    void setBanner(@NotNull Clan clan);

    /** Completes once the save is stored, or once it is handed off where storing it is not waited on. */
    @NotNull CompletableFuture<Void> saveVault(@NotNull Clan clan);

    /** Completes once the save is stored, or once it is handed off where storing it is not waited on. */
    @NotNull CompletableFuture<Void> saveMailbox(@NotNull Clan clan);

    /** Persists a chunk the clan just added to its territory, as {@link UtilWorld#chunkToFile} names it. */
    void claim(@NotNull Clan clan, @NotNull String chunk, @Nullable UUID actor);

    void unclaim(@NotNull Clan clan, @NotNull String chunk, @Nullable UUID actor);

    /** Persists the clan's dominance over one enemy. */
    void setDominance(@NotNull IClan clan, @NotNull ClanEnemy enemy);

    /**
     * Persists what a kill did to both sides' dominance, which the caller has already applied.
     *
     * @param killerEnemy the killer's side of the enmity
     * @param killedEnemy the killed clan's side of the enmity
     * @param amount      the dominance the kill was worth
     */
    void killDominance(@NotNull IClan killer, @NotNull ClanEnemy killerEnemy, @NotNull IClan killed,
                       @NotNull ClanEnemy killedEnemy, double amount);

    /**
     * Starts a pillage, which ends the two clans' enmity, unless one between them is running already.
     *
     * @return whether this call started it, so the server that started it is the one that acts on it
     */
    @NotNull CompletableFuture<Boolean> pillage(@NotNull Pillage pillage);

    /**
     * Records an event that changes nothing stored about the clan, such as an invite, a request or a destroyed core.
     * This server writes it, since it happened here only.
     */
    void record(@NotNull ClanEventEntry event);
}
