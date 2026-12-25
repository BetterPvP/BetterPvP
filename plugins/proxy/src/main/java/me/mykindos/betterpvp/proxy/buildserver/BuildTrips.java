package me.mykindos.betterpvp.proxy.buildserver;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import me.mykindos.betterpvp.network.protocol.BuildMessages;
import me.mykindos.betterpvp.network.protocol.PlayerRoster;
import me.mykindos.betterpvp.proxy.network.FirstServers;
import me.mykindos.betterpvp.proxy.network.PlayerPresence;
import me.mykindos.betterpvp.proxy.network.ProxyBus;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Takes players to the build server and back. */
public class BuildTrips {

    private final ProxyServer proxy;
    private final ProxyBus bus;
    private final PlayerPresence presence;
    private final BuildServer buildServer;
    private final BuildAccess access;
    private final FirstServers firstServers;
    private final Map<UUID, CompletableFuture<Optional<RegisteredServer>>> waiting = new ConcurrentHashMap<>();

    public BuildTrips(ProxyServer proxy, ProxyBus bus, PlayerPresence presence, BuildServer buildServer,
                      BuildAccess access, FirstServers firstServers) {
        this.proxy = proxy;
        this.bus = bus;
        this.presence = presence;
        this.buildServer = buildServer;
        this.access = access;
        this.firstServers = firstServers;
    }

    public void listen() {
        bus.subscribe(BuildMessages.VISIT, (topic, payload) -> visit(payload));
    }

    /** Takes a builder there once the server is up. Asking again while it starts calls the trip off. */
    public void go(Player player) {
        if (isBuilding(player)) {
            player.sendMessage(Component.translatable("proxy.build.already-here", NamedTextColor.YELLOW));
            return;
        }
        if (cancel(player.getUniqueId())) {
            player.sendMessage(Component.translatable("proxy.build.cancelled", NamedTextColor.YELLOW));
            return;
        }

        final CompletableFuture<Optional<RegisteredServer>> trip = buildServer.open(
                () -> player.sendMessage(Component.translatable("proxy.build.starting", NamedTextColor.GREEN)));
        waiting.put(player.getUniqueId(), trip);
        trip.thenAccept(server -> {
            waiting.remove(player.getUniqueId(), trip);
            server.ifPresentOrElse(found -> connect(player, found),
                    () -> player.sendMessage(Component.translatable("proxy.build.unavailable", NamedTextColor.RED)));
        });
    }

    /** Lets {@code name} in for one visit and sends them there, whichever proxy they are on. */
    public void send(CommandSource sender, String name) {
        final Optional<PlayerRoster.Entry> found = presence.find(name);
        if (found.isEmpty()) {
            sender.sendMessage(Component.translatable("proxy.build.send.not-online", NamedTextColor.RED, Component.text(name)));
            return;
        }

        final PlayerRoster.Entry target = found.get();
        final Component targetName = Component.text(target.getName());
        buildServer.open(() -> sender.sendMessage(Component.translatable("proxy.build.send.starting", NamedTextColor.GREEN, targetName)))
                .thenAccept(server -> {
                    if (server.isEmpty()) {
                        sender.sendMessage(Component.translatable("proxy.build.unavailable", NamedTextColor.RED));
                        return;
                    }
                    bus.publish(BuildMessages.VISIT, Map.of(BuildMessages.PLAYER, target.getPlayer().toString()));
                    sender.sendMessage(Component.translatable("proxy.build.send.sent", NamedTextColor.GREEN, targetName));
                });
    }

    void visit(Map<String, String> payload) {
        final UUID uuid = UUID.fromString(payload.get(BuildMessages.PLAYER));
        proxy.getPlayer(uuid).filter(player -> !isBuilding(player)).ifPresent(player ->
                // The sender's proxy can know a new server before this one does, so this one asks for it as well.
                buildServer.open(() -> { }).thenAccept(server -> server.ifPresent(found -> {
                    access.allowVisit(uuid);
                    player.sendMessage(Component.translatable("proxy.build.visiting", NamedTextColor.GREEN));
                    // A move that fails before the guard sees it must not leave the visit open for later.
                    player.createConnectionRequest(found).connect().whenComplete((result, error) -> access.forget(uuid));
                })));
    }

    /** Sends a player back to where a join would put them. */
    public void leave(Player player) {
        firstServers.serverFor(player.getUniqueId()).thenAccept(name -> name.flatMap(proxy::getServer).ifPresentOrElse(
                server -> connect(player, server),
                () -> player.sendMessage(Component.translatable("proxy.network.unavailable", NamedTextColor.RED))));
    }

    public boolean isBuilding(Player player) {
        return player.getCurrentServer().map(current -> BuildAccess.isBuildServer(current.getServer())).orElse(false);
    }

    /** Whether there was a trip to call off. */
    public boolean cancel(UUID player) {
        final CompletableFuture<Optional<RegisteredServer>> trip = waiting.remove(player);
        return trip != null && trip.cancel(false);
    }

    private void connect(Player player, RegisteredServer server) {
        player.createConnectionRequest(server).fireAndForget();
    }
}
