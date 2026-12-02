package me.mykindos.betterpvp.core.world.site;

import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.Location;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.concurrent.CompletableFuture;

/**
 * A player who arrives at once when teleported asynchronously. MockBukkit doesn't implement it, and its exception marks
 * the test skipped rather than failed.
 */
public class TeleportingPlayer extends PlayerMock {

    public TeleportingPlayer(@NotNull ServerMock server, @NotNull String name) {
        super(server, name);
    }

    /** Adds a new one to the server. */
    public static @NotNull TeleportingPlayer join(@NotNull ServerMock server, @NotNull String name) {
        final TeleportingPlayer player = new TeleportingPlayer(server, name);
        server.addPlayer(player);
        return player;
    }

    @Override
    public @NotNull CompletableFuture<Boolean> teleportAsync(@NotNull Location location,
                                                             @NotNull PlayerTeleportEvent.TeleportCause cause,
                                                             @NotNull TeleportFlag... flags) {
        return CompletableFuture.completedFuture(teleport(location, cause));
    }
}
