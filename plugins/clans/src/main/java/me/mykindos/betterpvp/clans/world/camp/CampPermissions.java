package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.writer.CampGrant;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * What each rank of a clan may do in its camp. A camp uses the configured defaults until the clan changes something,
 * after which it keeps its own copy.
 */
@Singleton
@CustomLog
public class CampPermissions {

    private final ClanManager clanManager;
    private final CampStore store;
    private final CampConfig config;
    private final ClanWriter writer;

    @Inject
    CampPermissions(@NotNull ClanManager clanManager, @NotNull CampStore store, @NotNull CampConfig config,
                    @NotNull ClanWriter writer) {
        this.clanManager = clanManager;
        this.store = store;
        this.config = config;
        this.writer = writer;
    }

    /**
     * Whether {@code player} may take {@code action} in camp {@code clanId}: a member if their rank allows it, a member
     * of an allied clan if the Ally row allows it. The leader may always do everything, so a clan can never lock its
     * own leader out.
     */
    public boolean allows(@NotNull Player player, long clanId, @NotNull ConstructionAction action) {
        final Optional<Clan> owner = clanManager.getClanById(clanId);
        if (owner.isEmpty()) {
            return false;
        }
        final Optional<ClanMember> member = owner.get().getMemberByUUID(player.getUniqueId());
        if (member.isPresent()) {
            return granted(clanId, member.get().getRank()).contains(action);
        }
        return isAlly(owner.get(), player) && allyActions(clanId).contains(action);
    }

    /** Whether {@code player} may take {@code action} on camp {@code clanId}'s settlers. Only members can. */
    public boolean allows(@NotNull Player player, long clanId, @NotNull SettlerAction action) {
        return clanManager.getClanById(clanId)
                .flatMap(owner -> owner.getMemberByUUID(player.getUniqueId()))
                .map(member -> settlerActions(clanId, member.getRank()).contains(action))
                .orElse(false);
    }

    public @NotNull Set<SettlerAction> settlerActions(long clanId, @NotNull ClanMember.MemberRank rank) {
        if (rank == ClanMember.MemberRank.LEADER) {
            return EnumSet.allOf(SettlerAction.class);
        }
        return store.cached(clanId)
                .map(camp -> camp.getSettlerPermissions() == null
                        ? config.defaultSettlerPermissions() : camp.getSettlerPermissions())
                .map(permissions -> permissions.getOrDefault(rank, Set.of()))
                .orElse(Set.of());
    }

    /** Grants or takes away settler {@code action} for {@code rank}. */
    public void set(long clanId, @NotNull ClanMember.MemberRank rank, @NotNull SettlerAction action, boolean allowed) {
        writer.setCampPermission(clanId, new CampGrant(CampGrant.Scope.RANK_SETTLER, rank, action.name(), allowed));
    }

    /** Whether {@code player} may open containers in camp {@code clanId}: every member, and allies if allowed. */
    public boolean mayOpenContainers(@NotNull Player player, long clanId) {
        return clanManager.getClanById(clanId)
                .map(owner -> owner.getMemberByUUID(player.getUniqueId()).isPresent()
                        || isAlly(owner, player) && allyContainers(clanId))
                .orElse(false);
    }

    public @NotNull Set<ConstructionAction> allyActions(long clanId) {
        return store.cached(clanId)
                .map(camp -> camp.getAllyActions() == null ? config.defaultAllyActions() : camp.getAllyActions())
                .orElse(Set.of());
    }

    public boolean allyContainers(long clanId) {
        return store.cached(clanId)
                .map(camp -> camp.getAllyContainers() == null ? config.isAllyContainers() : camp.getAllyContainers())
                .orElse(false);
    }

    /** Grants or takes away {@code action} for allies. */
    public void setAlly(long clanId, @NotNull ConstructionAction action, boolean allowed) {
        writer.setCampPermission(clanId, new CampGrant(CampGrant.Scope.ALLY_CONSTRUCTION, null, action.name(), allowed));
    }

    public void setAllyContainers(long clanId, boolean allowed) {
        writer.setCampPermission(clanId, new CampGrant(CampGrant.Scope.ALLY_CONTAINERS, null, null, allowed));
    }

    private static boolean isAlly(@NotNull Clan owner, @NotNull Player player) {
        return owner.getAlliances().stream()
                .anyMatch(alliance -> alliance.getClan().getMembers().stream()
                        .anyMatch(member -> member.getUuid().equals(player.getUniqueId())));
    }

    public @NotNull Set<ConstructionAction> granted(long clanId, @NotNull ClanMember.MemberRank rank) {
        if (rank == ClanMember.MemberRank.LEADER) {
            return EnumSet.allOf(ConstructionAction.class);
        }
        return store.cached(clanId)
                .map(camp -> camp.getPermissions() == null ? config.defaultPermissions() : camp.getPermissions())
                .map(permissions -> permissions.getOrDefault(rank, Set.of()))
                .orElse(Set.of());
    }

    /** Grants or takes away {@code action} for {@code rank}. */
    public void set(long clanId, @NotNull ClanMember.MemberRank rank, @NotNull ConstructionAction action, boolean allowed) {
        writer.setCampPermission(clanId, new CampGrant(CampGrant.Scope.RANK_CONSTRUCTION, rank, action.name(), allowed));
    }

    /**
     * Applies {@code grant} to this server's copy of camp {@code clanId}. Every server hears of a grant, and
     * {@link CampStore#changed(long)} writes it only where nothing can race the write.
     */
    public void apply(long clanId, @NotNull CampGrant grant) {
        if (change(clanId, grant)) {
            store.changed(clanId);
        }
    }

    /** Applies {@code grant} and writes it, for the only server on a network, which nothing else can race. */
    public void applyAndWrite(long clanId, @NotNull CampGrant grant) {
        apply(clanId, grant);
    }

    /**
     * The grants stored apart from camp {@code clanId}'s record, for the server opening it to {@link #applyAll apply}.
     * Grants made while no server hosted the camp reach its record this way. Fails when they cannot be read, so the
     * camp is not opened without them.
     */
    public @NotNull CompletableFuture<List<CampGrant>> storedGrants(long clanId) {
        return writer.campGrants(clanId).whenComplete((grants, ex) -> {
            if (ex != null) {
                log.error("Could not read the stored camp permissions for clan {}", clanId, ex).submit();
            }
        });
    }

    /** Applies each of {@code grants} to this server's copy of camp {@code clanId}, which must already be read. */
    public void applyAll(long clanId, @NotNull List<CampGrant> grants) {
        grants.forEach(grant -> apply(clanId, grant));
    }

    /** Whether applying {@code grant} changed the held camp. */
    private boolean change(long clanId, @NotNull CampGrant grant) {
        final Optional<Camp> held = store.cached(clanId);
        if (held.isEmpty()) {
            return false;
        }
        final Camp camp = held.get();
        return switch (grant.getScope()) {
            // Stored grants can name an action there is no longer
            case RANK_CONSTRUCTION -> ConstructionAction.saved(grant.getAction())
                    .map(action -> toggle(camp.ownPermissions(config.defaultPermissions())
                            .get(Objects.requireNonNull(grant.getRank())), action, grant.isAllowed()))
                    .orElse(false);
            case RANK_SETTLER -> Arrays.stream(SettlerAction.values())
                    .filter(action -> action.name().equals(grant.getAction()))
                    .anyMatch(action -> toggle(camp.ownSettlerPermissions(config.defaultSettlerPermissions())
                            .computeIfAbsent(Objects.requireNonNull(grant.getRank()),
                                    unused -> EnumSet.noneOf(SettlerAction.class)), action, grant.isAllowed()));
            case ALLY_CONSTRUCTION -> ConstructionAction.saved(grant.getAction())
                    .map(action -> toggle(camp.ownAllyActions(config.defaultAllyActions()), action, grant.isAllowed()))
                    .orElse(false);
            case ALLY_CONTAINERS -> {
                final boolean changed = !Boolean.valueOf(grant.isAllowed()).equals(camp.getAllyContainers());
                camp.setAllyContainers(grant.isAllowed());
                yield changed;
            }
        };
    }

    private static <T> boolean toggle(@NotNull Set<T> actions, @NotNull T action, boolean allowed) {
        return allowed ? actions.add(action) : actions.remove(action);
    }
}
