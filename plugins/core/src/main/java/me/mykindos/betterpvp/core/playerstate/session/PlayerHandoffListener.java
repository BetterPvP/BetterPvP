package me.mykindos.betterpvp.core.playerstate.session;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.agones.ServerDrainEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Runs the {@link PlayerHandoff} around logins, joins and quits. Does nothing while players are not shared. */
@CustomLog
@Singleton
public class PlayerHandoffListener implements Listener {

    private final Core core;
    private final PlayerHandoff handoff;

    @Inject
    public PlayerHandoffListener(@NotNull Core core, @NotNull PlayerHandoff handoff) {
        this.core = core;
        this.handoff = handoff;
        handoff.onWanted(player -> UtilServer.runTask(core, () -> wanted(player)));
    }

    /** Hands over a player the next server is claiming, and takes them back if they are still here 10 seconds later. */
    private void wanted(@NotNull UUID id) {
        final Player player = Bukkit.getPlayer(id);
        if (player == null) {
            // Claimed here but still connecting, and now joining elsewhere
            handoff.releaseUnjoined(id);
            return;
        }
        handoff.handOver(player);
        UtilServer.runTaskLater(core, () -> {
            if (!player.isOnline()) {
                return;
            }
            // Outlasts the 30 seconds a server keeps a claim for a player who never arrived
            handoff.reclaim(player, Duration.ofSeconds(35)).thenAccept(owned -> {
                if (!owned) {
                    UtilServer.runTask(core, () -> player.kick(Translations.component("core.session.held")));
                }
            });
        }, 200L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (!handoff.isActive() || event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }

        boolean claimed;
        try {
            claimed = handoff.arrive(event.getUniqueId(), Duration.ofSeconds(20)).join();
        } catch (RuntimeException failure) {
            log.error("Could not take over {} from the sessions service", event.getName(), failure).submit();
            claimed = false;
        }
        if (!claimed) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Translations.component("core.session.held"));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        if (!handoff.isActive()) {
            return;
        }
        final Player player = event.getPlayer();
        // Their claim went to another server while they were still connecting, so nothing they do here would be kept
        if (!handoff.owned().contains(player.getUniqueId())) {
            player.kick(Translations.component("core.session.held"));
            return;
        }
        handoff.join(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        if (!handoff.isActive()) {
            return;
        }
        final var leaving = handoff.quit(event.getPlayer());
        // The process may end before an async save would, so a stopping server waits for it
        if (Bukkit.isStopping()) {
            leaving.join();
        }
    }

    // Released before the drain moves anyone, because the next server waits for the release before it lets them in
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrain(ServerDrainEvent event) {
        if (!handoff.isActive()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            handoff.leave(player);
        }
    }

    @UpdateEvent(delay = 5000, isAsync = true)
    public void heartbeat() {
        if (!handoff.isActive()) {
            return;
        }
        handoff.heartbeat();
        final Set<UUID> online = Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).collect(Collectors.toSet());
        handoff.releaseAbandoned(online);
    }

    @UpdateEvent(delay = 60_000)
    public void autosave() {
        if (!handoff.isActive()) {
            return;
        }
        for (UUID id : handoff.owned()) {
            final Player player = Bukkit.getPlayer(id);
            if (player != null) {
                handoff.save(player).thenAccept(saved -> {
                    // A save the store turns down means a newer lease fenced the player, so their play here is not kept
                    if (!saved && handoff.owned().contains(id)) {
                        log.warn("{} lost their lease on this server, sending them back through the proxy", player.getName()).submit();
                        UtilServer.runTask(core, () -> player.kick(Translations.component("core.session.held")));
                    }
                });
            }
        }
    }
}
