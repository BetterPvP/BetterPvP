package me.mykindos.betterpvp.core.framework.agones;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.Config;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.network.protocol.RolloutMessages;
import me.mykindos.betterpvp.network.protocol.ServerKicks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import sun.misc.Signal;

import java.util.List;

/**
 * Empties the server before it stops: refuses arrivals, lets features save, moves players off, then tells Agones it
 * is done and stops. Runs when {@link #drain()} is called, or after a countdown on SIGTERM when an Agones sidecar is
 * present and when Placement says this server runs an older version of its fleet.
 */
@BPvPListener
@Singleton
@CustomLog
public class ServerDrain implements Listener {

    private final Core core;
    private final AgonesLifecycle lifecycle;
    private final GameServerSdk sdk;
    private final NetworkLayer network;

    @Inject
    @Config(path = "core.agones.drainTarget", defaultValue = "hub")
    private String drainTarget;

    @Inject
    @Config(path = "core.agones.drainSeconds", defaultValue = "30")
    private int drainSeconds;

    @Inject
    @Config(path = "core.agones.drainCountdownSeconds", defaultValue = "120")
    private int countdownSeconds;

    /** True from the start of the countdown, so the server takes nobody new while its players wait. */
    @Getter
    private volatile boolean draining;
    private boolean emptying;
    private int remaining;
    private BukkitTask countdown;
    private long deadline;
    private BukkitTask waiting;

    @Inject
    public ServerDrain(Core core, AgonesLifecycle lifecycle, GameServerSdk sdk, NetworkLayer network) {
        this.core = core;
        this.lifecycle = lifecycle;
        this.sdk = sdk;
        this.network = network;
    }

    /**
     * Takes over SIGTERM so the server keeps ticking while it empties, rather than stopping at once. Kubernetes
     * sends it when a pod is deleted, and kills the pod when its grace period runs out.
     */
    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (!sdk.isEnabled() || event.getType() != ServerLoadEvent.LoadType.STARTUP) {
            return;
        }

        try {
            Signal.handle(new Signal("TERM"), signal -> UtilServer.runTask(core, this::drainAfterCountdown));
        } catch (IllegalArgumentException exception) {
            log.warn("Could not take over SIGTERM, the server will stop without draining").submit();
        }
        network.bus().subscribe(RolloutMessages.OUTDATED, this::onOutdated);
    }

    private void onOutdated(@NotNull BusMessage message) {
        if (Core.getCurrentRealm().getServer().getName().equals(message.getOrDefault(RolloutMessages.SERVER, ""))) {
            UtilServer.runTask(core, this::drainAfterCountdown);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onArrival(AsyncPlayerPreLoginEvent event) {
        if (draining) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    Translations.component("core.server.draining").color(NamedTextColor.RED));
        }
    }

    /**
     * Tells the players online that the server is closing, and {@link #drain() drains} once the countdown runs out or
     * everyone has left. An empty server drains at once. Call on the main thread. Calling again does nothing.
     */
    public void drainAfterCountdown() {
        if (draining) {
            return;
        }
        if (countdownSeconds <= 0 || Bukkit.getOnlinePlayers().isEmpty()) {
            drain();
            return;
        }

        draining = true;
        remaining = countdownSeconds;
        log.info("Moving {} players off in {} seconds", Bukkit.getOnlinePlayers().size(), countdownSeconds).submit();
        countdown = Bukkit.getScheduler().runTaskTimer(core, this::tick, 0L, 20L);
    }

    void tick() {
        if (remaining <= 0 || Bukkit.getOnlinePlayers().isEmpty()) {
            drain();
            return;
        }

        if (remaining == countdownSeconds || remaining == 60 || remaining == 30 || remaining == 10) {
            final Component left = Component.text(String.format("%d:%02d", remaining / 60, remaining % 60),
                    NamedTextColor.YELLOW);
            Bukkit.getOnlinePlayers().forEach(player -> UtilMessage.message(player, "core.prefix.server",
                    "core.server.closing.countdown", left));
        }
        remaining--;
    }

    /**
     * Starts emptying the server now, cutting short any countdown. Call on the main thread. Calling again while
     * emptying does nothing.
     */
    public void drain() {
        if (emptying) {
            return;
        }
        if (countdown != null) {
            countdown.cancel();
            countdown = null;
        }
        draining = true;
        emptying = true;
        Bukkit.getOnlinePlayers().forEach(player -> UtilMessage.message(player, "core.prefix.server",
                "core.server.closing.moving"));
        log.info("Draining: refusing arrivals and moving {} players to {}", Bukkit.getOnlinePlayers().size(),
                drainTarget).submit();

        final ServerDrainEvent event = new ServerDrainEvent(drainTarget);
        Bukkit.getPluginManager().callEvent(event);
        Bukkit.savePlayers();
        for (World world : Bukkit.getWorlds()) {
            world.save();
        }

        final List<Player> players = Bukkit.getOnlinePlayers().stream()
                .filter(player -> !event.isClaimed(player))
                .map(player -> (Player) player)
                .toList();
        if (!players.isEmpty()) {
            network.transfer().transferAll(players, drainTarget);
        }

        deadline = System.currentTimeMillis() + drainSeconds * 1000L;
        waiting = Bukkit.getScheduler().runTaskTimer(core, this::checkEmpty, 20L, 20L);
    }

    void checkEmpty() {
        final int left = Bukkit.getOnlinePlayers().size();
        if (left > 0 && System.currentTimeMillis() < deadline) {
            return;
        }

        if (left > 0) {
            log.warn("Drain timed out with {} players still online", left).submit();
            // Paper's own shutdown kick reads as deliberate to the proxy, which would disconnect them.
            List.copyOf(Bukkit.getOnlinePlayers()).forEach(player -> player.kick(closing(player),
                    PlayerKickEvent.Cause.PLUGIN));
        }
        waiting.cancel();
        lifecycle.shutdown();
        Bukkit.shutdown();
    }

    /** Marked {@link ServerKicks#CLOSING}, so the proxy moves the player on, with the usual message as its fallback. */
    private static @NotNull Component closing(@NotNull Player player) {
        final Component message = GlobalTranslator.render(Translations.component("core.server.draining"), player.locale());
        return Component.translatable(ServerKicks.CLOSING, PlainTextComponentSerializer.plainText().serialize(message));
    }

}
