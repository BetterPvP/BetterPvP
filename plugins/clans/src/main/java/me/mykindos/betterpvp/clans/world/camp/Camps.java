package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandedElsewhereEvent;
import me.mykindos.betterpvp.clans.clans.writer.CampGrant;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.world.site.Admission;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstanceDormantEvent;
import me.mykindos.betterpvp.core.world.site.SiteInstanceHandoffEvent;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import me.mykindos.betterpvp.core.world.site.SiteOwnership;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Everything the site framework has to be told in order for a clan to have a camp, and nothing else.
 * <p>
 * A camp is an owned site whose owner is a clan id, so the framework works in numbers and never learns what a clan
 * is. What is registered here is what makes that number mean something: which clan a player belongs to, what their
 * camp is built from, and who may walk into one.
 */
@Singleton
@CustomLog
public class Camps implements Listener, SiteOwnership {

    /** The site id a camp is configured under. */
    public static final String SITE_ID = "camp";

    private final TypedConfig<CampServerConfig> config;

    private final ClanManager clanManager;
    private final CampStore store;
    private final SiteInstances instances;
    private final CampPermissions permissions;
    private final CampDepartures departures;

    @Inject
    Camps(@NotNull ClanManager clanManager, @NotNull CampStore store, @NotNull SiteInstances instances,
          @NotNull SiteOwners owners, @NotNull TypedConfig<CampServerConfig> config,
          @NotNull CampPermissions permissions, @NotNull CampDepartures departures) {
        this.config = config;
        this.clanManager = clanManager;
        this.store = store;
        this.instances = instances;
        this.permissions = permissions;
        this.departures = departures;

        owners.register(SITE_ID, this);
        Admission.register("clan", (key, occupants, party) -> admits(key, party.getMembers()));
    }

    /** The camp belonging to a clan. */
    public static @NotNull SiteKey keyFor(long clanId) {
        return SiteKey.of(SITE_ID, clanId);
    }

    public static @NotNull SiteKey keyFor(@NotNull Clan clan) {
        return keyFor(clan.getId());
    }

    /** The clan whose camp {@code world} is, if it is a camp. */
    public @NotNull OptionalLong clanOf(@NotNull World world) {
        return instances.byWorld(world.getName())
                .map(SiteInstance::getKey)
                .filter(key -> key.getSiteId().equals(SITE_ID))
                .map(key -> OptionalLong.of(key.getOwnerId()))
                .orElseGet(OptionalLong::empty);
    }

    /** Whether {@code player} belongs to the clan whose camp {@code world} is. */
    public boolean isMember(@NotNull Player player, @NotNull World world) {
        final OptionalLong clan = clanOf(world);
        return clan.isPresent() && isMember(player, clan.getAsLong());
    }

    /** Whether {@code player} belongs to clan {@code clanId}. */
    public boolean isMember(@NotNull Player player, long clanId) {
        return clanManager.getClanByPlayer(player)
                .map(own -> own.getId() == clanId)
                .orElse(false);
    }

    @Override
    public @NotNull OptionalLong ownerOf(@NotNull Player player) {
        return clanManager.getClanByPlayer(player)
                .map(clan -> OptionalLong.of(clan.getId()))
                .orElseGet(OptionalLong::empty);
    }

    @Override
    public @NotNull Optional<String> templateFor(@NotNull SiteKey key) {
        return store.cached(key.getOwnerId())
                .map(Camp::getSkin)
                .map(skin -> config.get().getSkinFolder() + skin);
    }

    /**
     * A camp world is only opened once its record is read, since everything that fills it reads that record, and the
     * permissions stored apart from it are applied. Both are read at once, and the permissions are applied once the
     * record is held, so opening waits on the slower read rather than on both in turn. Either failing fails the open.
     */
    @Override
    public @NotNull CompletableFuture<Void> prepare(@NotNull SiteKey key) {
        final long clanId = key.getOwnerId();
        final CompletableFuture<List<CampGrant>> grants = permissions.storedGrants(clanId);
        return store.load(clanId).thenCombine(grants, (camp, stored) -> {
            permissions.applyAll(clanId, stored);
            camp.returnLockboxItems();
            return null;
        });
    }

    /**
     * Reads a joining player's camp long before they could travel to it, so the answer is already in hand when a
     * world is being opened on the main thread.
     */
    @EventHandler
    public void onJoin(@NotNull ClientJoinEvent event) {
        clanManager.getClanByPlayer(event.getPlayer()).ifPresent(clan -> store.load(clan.getId()));
    }

    /** A disbanded clan's camp goes with it, both the world it stood in and the record of what was in it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDisband(@NotNull ClanDisbandEvent event) {
        discard(event.getClan());
    }

    /** A clan disbanded on another server may still have its camp open here, which only this server can close. */
    @EventHandler
    public void onDisbandedElsewhere(@NotNull ClanDisbandedElsewhereEvent event) {
        discard(event.getClan());
    }

    private void discard(@NotNull Clan clan) {
        final SiteKey key = keyFor(clan);
        store.delete(key.getOwnerId());

        // Everyone inside leaves first, since closing a world drops whoever is left into the server's default one
        instances.forKey(key).forEach(instance -> departures.clear(instance)
                .thenCompose(unused -> instances.release(instance.getId(), true))
                .exceptionally(ex -> {
                    log.warn("Could not release the camp world for disbanded clan {}", key.getOwnerId(), ex).submit();
                    return null;
                }));
    }

    /** Writes down every camp that changed since the last pass, so a crash loses seconds of work rather than a session. */
    @UpdateEvent(delay = 5000)
    public void saveChanged() {
        store.flush();
    }

    /** Writes a camp down once its world closes, which is the last moment anything in it can have changed. */
    @EventHandler
    public void onDormant(@NotNull SiteInstanceDormantEvent event) {
        final SiteKey key = event.getInstance().getKey();
        if (key.getSiteId().equals(SITE_ID)) {
            store.save(key.getOwnerId());
        }
    }

    /**
     * Writes a camp down for the server taking it over and lets go of it here, so nothing on this server writes it
     * again.
     */
    @EventHandler
    public void onHandoff(@NotNull SiteInstanceHandoffEvent event) {
        final SiteKey key = event.getInstance().getKey();
        if (key.getSiteId().equals(SITE_ID)) {
            event.waitFor(store.save(key.getOwnerId()).thenRun(() -> store.forget(key.getOwnerId())));
        }
    }

    /**
     * Whether a whole party may enter a camp.
     * <p>
     * Allies count, because a crew travels as one party and is admitted or refused as one. Members only would mean
     * a captain could not bring an ally to their own camp, and that ally would be left with nowhere to go rather than
     * merely being turned away at the door.
     */
    private boolean admits(@NotNull SiteKey key, @NotNull Set<UUID> party) {
        final Optional<Clan> owner = clanManager.getClanById(key.getOwnerId());
        if (owner.isEmpty()) {
            return false;
        }

        final Set<UUID> welcome = new HashSet<>();
        owner.get().getMembers().forEach(member -> welcome.add(member.getUuid()));
        owner.get().getAlliances().forEach(alliance ->
                alliance.getClan().getMembers().forEach(member -> welcome.add(member.getUuid())));

        return welcome.containsAll(party);
    }
}
