package me.mykindos.betterpvp.buildserver;

import io.papermc.paper.event.player.PlayerFailMoveEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import me.mykindos.betterpvp.buildmod.protocol.Center;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.Noclip;
import me.mykindos.betterpvp.datapoint.Shape;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** Moves builders around in builds: through blocks, to the middle of one, and to a datapoint. */
@Singleton
class Movement implements Listener {

    /** How far from a datapoint someone lands, and the most for a large one. */
    private static final double AWAY = 3;
    private static final double FURTHEST = 24;
    private static final int DIRECTIONS = 8;

    private final BuildServerPlugin plugin;
    private final DatapointEditor datapoints;
    private final Set<UUID> noclip = new HashSet<>();

    @Inject
    Movement(BuildServerPlugin plugin, DatapointEditor datapoints) {
        this.plugin = plugin;
        this.datapoints = datapoints;
    }

    void switchNoclip(Player player, boolean on) {
        if (on && BuildNames.of(player.getWorld()).isEmpty()) {
            return;
        }
        // The mod hears of it first, since on the ground the game would stop their flight again
        ModMessages.send(plugin, player, new Noclip(on));
        if (on) {
            noclip.add(player.getUniqueId());
            player.setAllowFlight(true);
            player.setFlying(true);
        } else {
            noclip.remove(player.getUniqueId());
        }
        // Inside a block the game would make them crawl
        player.setPose(Pose.STANDING, on);
    }

    /** The server would pull them back out of a block. */
    @EventHandler
    public void onFailedMove(PlayerFailMoveEvent event) {
        final boolean inBlock = event.getFailReason() == PlayerFailMoveEvent.FailReason.CLIPPED_INTO_BLOCK
                || event.getFailReason() == PlayerFailMoveEvent.FailReason.MOVED_WRONGLY;
        if (inBlock && noclip.contains(event.getPlayer().getUniqueId()) && Builders.isBuilder(event.getPlayer())) {
            event.setAllowed(true);
            event.setLogWarning(false);
        }
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        end(event.getPlayer());
    }

    /** A game mode says who can fly. */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onChangedGameMode(PlayerGameModeChangeEvent event) {
        end(event.getPlayer());
    }

    private void end(Player player) {
        if (noclip.contains(player.getUniqueId())) {
            switchNoclip(player, false);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        noclip.remove(event.getPlayer().getUniqueId());
    }

    void center(Player player, Center center) {
        if (BuildNames.of(player.getWorld()).isEmpty()) {
            return;
        }
        final Location at = player.getLocation();
        at.set(at.getBlockX() + 0.5, at.getBlockY() + (center.isHalfway() ? 0.5 : 0), at.getBlockZ() + 0.5);
        player.teleportAsync(at).thenAccept(moved -> {
            if (center.isHalfway() && player.getAllowFlight()) {
                // They would fall out of the middle
                player.setFlying(true);
            }
        });
    }

    void goTo(Player player, String id) {
        final World world = player.getWorld();
        datapoints.find(world, id).map(datapoint -> spotsAround(world, datapoint)).ifPresent(spots ->
                // Looking at the blocks of a chunk that isn't loaded would hold up the server
                CompletableFuture.allOf(spots.stream().map(world::getChunkAtAsync).toArray(CompletableFuture[]::new)).thenCompose(loaded -> player.teleportAsync(
                        // One in a wall will do when everything around it is solid
                        spots.stream().filter(Movement::isFree).findFirst().orElse(spots.getFirst()))).thenAccept(moved -> {
                            if (player.getAllowFlight()) {
                                player.setFlying(true);
                            }
                        }));
    }

    private static boolean isFree(Location feet) {
        return !feet.getBlock().isSolid() && !feet.clone().add(0, 1, 0).getBlock().isSolid();
    }

    /** Spots beside a datapoint that look at it. The first one is in front of it when it faces somewhere. */
    private static List<Location> spotsAround(World world, Datapoint datapoint) {
        final boolean isArea = datapoint.getShape() != Shape.POINT && datapoint.getShape() != Shape.PERSPECTIVE;
        final BoundingBox space = datapoint.getPositions().stream().map(at -> new Vector(at.getX(), at.getY(), at.getZ()))
                .map(at -> BoundingBox.of(at, at)).reduce(BoundingBox::union).orElseThrow();
        final Vector target = space.getCenter();
        final double away = Math.min(FURTHEST, Math.max(space.getWidthX(), space.getWidthZ()) / 2 + AWAY);
        final double feet = isArea ? space.getMaxY() + 1 : target.getY();
        // The mod shows one that faces somewhere as a figure or a small box on its feet
        final double height = datapoint.getShape() == Shape.PERSPECTIVE ? 0.5 : 0;
        return IntStream.range(0, DIRECTIONS).mapToObj(turn -> {
            final double angle = Math.toRadians(datapoint.getYaw() + turn * 360.0 / DIRECTIONS);
            final Location spot = new Location(world, target.getX() - Math.sin(angle) * away, feet, target.getZ() + Math.cos(angle) * away);
            return spot.setDirection(target.clone().add(new Vector(0, height, 0)).subtract(spot.toVector().add(new Vector(0, 1.62, 0))));
        }).toList();
    }
}
