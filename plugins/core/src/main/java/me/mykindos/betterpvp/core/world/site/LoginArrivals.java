package me.mykindos.betterpvp.core.world.site;

import com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent;
import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.AccessLevel;
import lombok.CustomLog;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.net.Arrival;
import me.mykindos.betterpvp.core.framework.net.RemoteInstance;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.playerstate.session.PlayerHandoff;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Reads why a player was sent here while they are still logging in, so a player sent to a site this server holds
 * spawns in it instead of being moved there after they join.
 * <p>
 * The arrival is claimed early in {@link AsyncPlayerPreLoginEvent}. For a site that opens here, being an unowned site
 * sent to this server or an owned one whose lease this server holds, the instance is opened at once, alongside the
 * session claim, and the login waits for it until {@link #OPEN_MILLIS} after it began. The landing point is chosen on
 * the main thread once the instance is ready, and becomes the spawn location. A login that cannot wait that long, or
 * whose arrival is for anywhere else, joins as usual and {@link Arrivals} moves it. A login that fails puts the
 * arrival back for the next attempt and gives up the seat it was counted in.
 */
@Singleton
@CustomLog
public class LoginArrivals implements Listener {

    private static final long CLAIM_MILLIS = 2_000L;
    private static final long OPEN_MILLIS = 8_000L;
    /** How long after its wait a login that never joined is given up, the time a session claim is given too. */
    private static final long ABANDONED_MILLIS = 120_000L;

    private final Core core;
    private final SiteRegistry registry;
    private final SiteInstances instances;
    private final SiteDirectory directory;
    private final Placement placement;
    private final LocalPlacement local;
    private final PlayerHandoff handoff;
    private final long openMillis;
    private final Map<UUID, Login> logins = new ConcurrentHashMap<>();

    @Inject
    LoginArrivals(@NotNull Core core, @NotNull SiteRegistry registry, @NotNull SiteInstances instances,
                  @NotNull SiteDirectory directory, @NotNull Placement placement, @NotNull LocalPlacement local,
                  @NotNull PlayerHandoff handoff) {
        this(core, registry, instances, directory, placement, local, handoff, OPEN_MILLIS);
    }

    /** @param openMillis how long after pre-login begins a login stops waiting for its instance */
    LoginArrivals(@NotNull Core core, @NotNull SiteRegistry registry, @NotNull SiteInstances instances,
                  @NotNull SiteDirectory directory, @NotNull Placement placement, @NotNull LocalPlacement local,
                  @NotNull PlayerHandoff handoff, long openMillis) {
        this.openMillis = openMillis;
        this.core = core;
        this.registry = registry;
        this.instances = instances;
        this.directory = directory;
        this.placement = placement;
        this.local = local;
        this.handoff = handoff;
    }

    /** What a login found: the arrival it claimed, and whether the player spawns where it says. */
    @Getter
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    static final class Login {
        private final @NotNull Optional<Arrival> arrival;
        private final long deadline;
        @Getter(AccessLevel.NONE)
        private volatile @Nullable CompletableFuture<SiteHandle> found;
        @Getter(AccessLevel.NONE)
        private volatile @Nullable CompletableFuture<Location> landing;
        @Getter(AccessLevel.NONE)
        private volatile @Nullable Location spawn;
        private volatile boolean landed;
    }

    /** Claims the arrival and starts opening its instance, before the session claim waits. Async thread. */
    @EventHandler(priority = EventPriority.LOW)
    public void onPreLogin(@NotNull AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }

        final UUID id = event.getUniqueId();
        final long deadline = System.currentTimeMillis() + openMillis;
        final CompletableFuture<Optional<Arrival>> claim = directory.claimArrival(id);
        final Optional<Arrival> arrival;
        try {
            arrival = claim.get(CLAIM_MILLIS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            claim.thenAccept(late -> late.ifPresent(put -> directory.expect(id, put)));
            return;
        } catch (ExecutionException | TimeoutException failure) {
            log.warn("Could not read why {} came here while they logged in", event.getName(), failure).submit();
            // Whatever the claim reads later goes back, so the join can still find it
            claim.thenAccept(late -> late.ifPresent(put -> directory.expect(id, put)));
            return;
        }

        final Login login = new Login(arrival, deadline);
        logins.put(id, login);
        arrival.filter(sent -> !sent.isDirect()).ifPresent(sent -> open(id, sent, login));
    }

    /** Waits for the instance opened above, after the session claim. Async thread. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void awaitOpening(@NotNull AsyncPlayerPreLoginEvent event) {
        final UUID id = event.getUniqueId();
        final Login login = logins.get(id);
        if (login == null) {
            return;
        }

        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            forget(id);
            return;
        }

        final CompletableFuture<Location> landing = login.landing;
        if (landing == null) {
            return;
        }

        try {
            login.spawn = landing.get(Math.max(0L, login.deadline - System.currentTimeMillis()), TimeUnit.MILLISECONDS);
        } catch (TimeoutException slow) {
            log.info("The site {} was sent for is still opening, landing them after they join", event.getName()).submit();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException failure) {
            log.warn("Could not open the site {} was sent for while they logged in", event.getName(), failure).submit();
        }
    }

    /** Spawns a player whose site opened in time at its landing point, and keeps them there through the join. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onSpawnLocation(@NotNull AsyncPlayerSpawnLocationEvent event) {
        final UUID id = event.getConnection().getProfile().getId();
        final Login login = id == null ? null : logins.get(id);
        final Location spawn = login == null ? null : login.spawn;
        if (spawn == null || !spawn.isWorldLoaded()) {
            return;
        }

        event.setSpawnLocation(spawn);
        login.landed = true;
        handoff.keepSpawn(id);
    }

    @EventHandler
    public void onConnectionClose(@NotNull PlayerConnectionCloseEvent event) {
        forget(event.getPlayerUniqueId());
    }

    /**
     * Gives up logins that never joined. A client that disconnects during pre-login closes before Paper has anybody to
     * report it for, so no event says so and their instance would count them as inside for good.
     */
    @UpdateEvent(delay = 10_000)
    public void releaseAbandoned() {
        releaseAbandoned(System.currentTimeMillis());
    }

    /** The arrival is not put back, since by now they may have joined somewhere else. */
    void releaseAbandoned(long now) {
        logins.forEach((id, login) -> {
            if (now - login.deadline > ABANDONED_MILLIS && Bukkit.getPlayer(id) == null && logins.remove(id, login)) {
                giveUpSeat(id, login);
            }
        });
    }

    /** Whether a player's login claimed an arrival, meaning somebody sent them here. */
    public boolean wasSent(@NotNull UUID player) {
        final Login login = logins.get(player);
        return login != null && login.arrival.isPresent();
    }

    /** Hands over what a joining player's login found, once. Empty for a player whose login claimed nothing. */
    @NotNull Optional<Login> take(@NotNull UUID player) {
        return Optional.ofNullable(logins.remove(player));
    }

    private void open(@NotNull UUID id, @NotNull Arrival arrival, @NotNull Login login) {
        final RemoteInstance sentFor = arrival.getInstance();
        final String here = currentServer();
        if (!sentFor.getServer().equals(here) || registry.get(sentFor.getSiteId()).isEmpty()) {
            return;
        }

        final SiteKey key = Arrivals.keyOf(sentFor);
        final Party party = Party.solo(id);
        // As Arrivals lands them: an owned site only through its lease, so a stale arrival opens nothing here
        final CompletableFuture<SiteHandle> found = key.isOwned()
                ? placement.locate(key, party)
                : instances.locate(key, party).thenApply(located ->
                        new SiteHandle(located.getId(), key, here, located.getWorldName()));
        final CompletableFuture<Location> landing = new CompletableFuture<>();
        found.whenComplete((handle, error) -> {
            if (error != null) {
                landing.completeExceptionally(error);
            } else if (!handle.getServer().equals(here) || handle.isPending()) {
                landing.complete(null);
            } else {
                UtilServer.runTask(core, () -> landing.complete(landingIn(handle, arrival.getLanding())));
            }
        });
        login.found = found;
        login.landing = landing;
    }

    /** The spot in a ready instance a player lands at, chosen the way a teleport there would. Main thread. */
    private @Nullable Location landingIn(@NotNull SiteHandle handle, @Nullable String landing) {
        final boolean ready = instances.find(handle.getInstanceId())
                .filter(instance -> instance.getState() == SiteInstance.State.READY)
                .isPresent();
        final World world = Bukkit.getWorld(handle.getWorld());
        return ready && world != null ? local.landingIn(world, handle, landing) : null;
    }

    /** Drops a login that never joined, putting its arrival back and letting go of the seat it was counted in. */
    private void forget(@NotNull UUID id) {
        final Login login = logins.remove(id);
        if (login == null) {
            return;
        }

        login.arrival.ifPresent(arrival -> directory.expect(id, arrival));
        giveUpSeat(id, login);
    }

    private void giveUpSeat(@NotNull UUID id, @NotNull Login login) {
        final CompletableFuture<SiteHandle> found = login.found;
        if (found != null) {
            found.thenAccept(handle -> instances.find(handle.getInstanceId())
                    .ifPresent(instance -> instances.abandon(instance, Party.solo(id))));
        }
    }

    private @NotNull String currentServer() {
        return Core.getCurrentRealm().getServer().getName();
    }
}
