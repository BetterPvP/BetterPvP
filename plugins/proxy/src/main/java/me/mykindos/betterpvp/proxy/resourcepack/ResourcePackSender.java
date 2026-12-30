package me.mykindos.betterpvp.proxy.resourcepack;

import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.PlayerResourcePackStatusEvent;
import com.velocitypowered.api.event.player.PlayerSettingsChangedEvent;
import com.velocitypowered.api.event.player.configuration.PlayerConfigurationEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Sends the release's packs as soon as a player joins the proxy, so they stay loaded across server switches, and turns
 * the player away when a pack is declined or fails. A player whose server is ready is held in configuration until the
 * packs load, because the client closes the pack prompt when it enters a world. A new release reaches online players
 * without a rejoin.
 */
public final class ResourcePackSender {

    /** Ends before the 2 minutes after which a game server gives up its claim on a player who hasn't joined. */
    private static final Duration LONGEST_HOLD = Duration.ofSeconds(100);

    private final ProxyServer proxyServer;
    private final Logger logger;
    private final PackReleaseFeed feed;
    private final Duration longestHold;
    /** Players sent the packs, by connection, since a refused second login of the same account also disconnects. */
    private final Map<Player, PackLoad> loads = new ConcurrentHashMap<>();

    public ResourcePackSender(ProxyServer proxyServer, Logger logger, PackReleaseFeed feed) {
        this(proxyServer, logger, feed, LONGEST_HOLD);
    }

    ResourcePackSender(ProxyServer proxyServer, Logger logger, PackReleaseFeed feed, Duration longestHold) {
        this.proxyServer = proxyServer;
        this.logger = logger;
        this.feed = feed;
        this.longestHold = longestHold;
    }

    /**
     * The first thing a client says once it is let in, so the packs load while the player waits for a server to start.
     * It holds their language, which the prompt is translated to.
     */
    @Subscribe
    public void onSettings(PlayerSettingsChangedEvent event) {
        send(event.getPlayer());
    }

    @Subscribe
    public EventTask onConfiguration(PlayerConfigurationEvent event) {
        final Player player = event.player();
        send(player);
        final PackLoad load = loads.get(player);
        if (load == null) {
            return null;
        }
        final CompletableFuture<Void> letIn = load.hold();
        if (letIn.isDone()) {
            return null;
        }
        CompletableFuture.delayedExecutor(longestHold.toMillis(), TimeUnit.MILLISECONDS)
                .execute(() -> endHold(player, load));
        return EventTask.resumeWhenComplete(letIn);
    }

    private void send(Player player) {
        final PackRelease release = feed.current().orElse(null);
        if (release == null) {
            return;
        }
        final PackLoad load = new PackLoad();
        load.add(release.getPacks());
        if (loads.putIfAbsent(player, load) == null && !release.getPacks().isEmpty()) {
            player.sendResourcePacks(request(release.getPacks(), true));
        }
    }

    /** Lets a player who is still downloading in, and turns away one who never answered the prompt. */
    private void endHold(Player player, PackLoad load) {
        if (load.letIn.isDone() || loads.get(player) != load) {
            return;
        }
        if (load.accepted) {
            load.letIn.complete(null);
        } else {
            player.disconnect(Component.translatable("core.resourcepack.declined"));
        }
    }

    @Subscribe
    public void onStatus(PlayerResourcePackStatusEvent event) {
        final PlayerResourcePackStatusEvent.Status status = event.getStatus();
        final Player player = event.getPlayer();
        final PackLoad load = loads.get(player);
        if (status.isIntermediate()) {
            if (load != null) {
                load.accepted = true;
            }
            return;
        }
        if (load == null || !load.pending.contains(event.getPackId())) {
            if (status != PlayerResourcePackStatusEvent.Status.SUCCESSFUL) {
                logger.warn("{} did not load pack {} ({})", player.getUsername(), event.getPackId(), status);
            }
            return;
        }
        if (status == PlayerResourcePackStatusEvent.Status.DECLINED) {
            player.disconnect(Component.translatable("core.resourcepack.declined"));
        } else if (status != PlayerResourcePackStatusEvent.Status.SUCCESSFUL) {
            player.disconnect(Component.translatable("core.resourcepack.failed"));
        } else {
            load.finish(event.getPackId());
        }
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        loads.remove(event.getPlayer());
    }

    /**
     * Sends online players the packs a new release changed and takes away the packs it dropped.
     */
    public void onReleaseChanged(PackRelease previous, PackRelease current) {
        if (previous == null) {
            return;
        }
        final Map<UUID, ReleasedPack> before = new HashMap<>();
        previous.getPacks().forEach(pack -> before.put(pack.getId(), pack));
        final List<ReleasedPack> changed = new ArrayList<>();
        for (ReleasedPack pack : current.getPacks()) {
            final ReleasedPack old = before.remove(pack.getId());
            if (old == null || !Objects.equals(old.getSha1(), pack.getSha1())) {
                changed.add(pack);
            }
        }
        for (Player player : proxyServer.getAllPlayers()) {
            final PackLoad load = loads.get(player);
            if (load == null) {
                continue;
            }
            load.add(changed);
            before.keySet().forEach(id -> {
                player.removeResourcePacks(id);
                load.finish(id);
            });
            if (!changed.isEmpty()) {
                player.sendResourcePacks(request(changed, false));
            }
        }
    }

    private ResourcePackRequest request(List<ReleasedPack> packs, boolean replace) {
        final List<ResourcePackInfo> infos = packs.stream().map(ReleasedPack::toInfo).toList();
        return ResourcePackRequest.resourcePackRequest()
                .packs(infos)
                .replace(replace)
                .required(true)
                .prompt(Component.translatable("core.resourcepack.prompt"))
                .build();
    }

    /** The packs a player needs before they enter a world. */
    private static final class PackLoad {

        private final Set<UUID> pending = ConcurrentHashMap.newKeySet();
        private final CompletableFuture<Void> letIn = new CompletableFuture<>();
        private volatile boolean accepted;
        private boolean held;

        /** A player who is in a world already plays on while a new pack loads. */
        private synchronized void add(List<ReleasedPack> packs) {
            if (!letIn.isDone()) {
                packs.forEach(pack -> pending.add(pack.getId()));
            }
        }

        private synchronized void finish(UUID pack) {
            pending.remove(pack);
            letInIfLoaded();
        }

        private synchronized CompletableFuture<Void> hold() {
            held = true;
            letInIfLoaded();
            return letIn;
        }

        private void letInIfLoaded() {
            if (held && pending.isEmpty()) {
                letIn.complete(null);
            }
        }
    }

}
