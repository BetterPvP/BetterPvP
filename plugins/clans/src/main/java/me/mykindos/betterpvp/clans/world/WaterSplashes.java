package me.mykindos.betterpvp.clans.world;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.world.ship.Berth;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSelector;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Splashes at random in the water around docks and ships, near the players there. A world with {@code dock} regions has
 * them around those. Any other world has them around its moored ships, which covers the ship at sea.
 */
@Singleton
public class WaterSplashes {

    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST);
    /** Small ones come up more often than big ones. */
    private static final List<SplashKind> OPEN_WATER = List.of(SplashKind.PLOP, SplashKind.PLOP, SplashKind.PLOP,
            SplashKind.RINGS, SplashKind.RINGS, SplashKind.RINGS, SplashKind.CROWN, SplashKind.CROWN, SplashKind.PLUNGE);
    private static final List<SplashKind> WALL = List.of(SplashKind.SLAP, SplashKind.FOAM, SplashKind.WASH);

    /** How far around a dock or a ship the water splashes, in blocks. */
    private static final int MARGIN = 16;
    private static final int NEAR_PLAYER = 24;
    /** How far the water may lie below a dock or a ship. */
    private static final int DROP = 8;
    private static final int ATTEMPTS = 10;
    private static final int WALL_REACH = 6;
    private static final int WALL_PROBES = 60;
    /** Where the game draws the surface of a full water block. */
    private static final double SURFACE = 8 / 9.0;

    private final WorldContentService contentService;
    private final Clans clans;
    private final ShipService ships;
    private final SoundManager sounds;
    private final List<Waters> waters = new ArrayList<>();
    private final List<Splash> splashes = new ArrayList<>();

    @Inject
    WaterSplashes(@NotNull WorldContentService contentService, @NotNull Clans clans, @NotNull ShipService ships,
                  @NotNull SoundManager sounds) {
        this.contentService = contentService;
        this.clans = clans;
        this.ships = ships;
        this.sounds = sounds;
    }

    public void register() {
        contentService.register(clans, new WorldContentBinding(WorldSelector.any(), () -> List.of(new Content())));
    }

    @UpdateEvent(delay = 700)
    public void splash() {
        waters.forEach(this::splash);
    }

    /** The splashes are drawn for a new picture every two ticks. */
    @UpdateEvent(delay = 100)
    public void animate() {
        final Iterator<Splash> each = splashes.iterator();
        while (each.hasNext()) {
            final Splash splash = each.next();
            splash.shown++;
            if (splash.shown < splash.kind.getFrames() * splash.kind.getLoops()) {
                splash.display.setItemStack(splash.kind.frame(splash.shown % splash.kind.getFrames()));
            } else {
                splash.display.remove();
                each.remove();
            }
        }
    }

    private void splash(@NotNull Waters around) {
        final ThreadLocalRandom random = ThreadLocalRandom.current();
        final List<Player> near = around.world.getPlayers().stream()
                .filter(player -> around.box.clone().expand(NEAR_PLAYER).contains(player.getLocation().toVector()))
                .toList();
        if (near.isEmpty()) {
            return;
        }
        final Location player = near.get(random.nextInt(near.size())).getLocation();
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            final double x = player.getX() + random.nextDouble(-NEAR_PLAYER, NEAR_PLAYER);
            final double z = player.getZ() + random.nextDouble(-NEAR_PLAYER, NEAR_PLAYER);
            final Block water = around.surface(x, z);
            if (water == null || SIDES.stream().anyMatch(side -> !isSurface(water.getRelative(side, 2)))) {
                continue;
            }
            if (random.nextBoolean() || !splashAgainstSomething(water)) {
                final Location at = new Location(around.world, x, water.getY() + SURFACE, z, random.nextFloat(360), 0);
                show(OPEN_WATER.get(random.nextInt(OPEN_WATER.size())), water, at);
            }
            return;
        }
    }

    /** Splashes against a post or a wall three blocks wide near {@code water}, if it finds one. */
    private boolean splashAgainstSomething(@NotNull Block water) {
        final ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int probe = 0; probe < WALL_PROBES; probe++) {
            final Block front = water.getRelative(random.nextInt(-WALL_REACH, WALL_REACH + 1), 0,
                    random.nextInt(-WALL_REACH, WALL_REACH + 1));
            final BlockFace way = SIDES.get(random.nextInt(SIDES.size()));
            final Block wall = front.getRelative(way);
            if (!isSurface(front) || !isWall(wall)) {
                continue;
            }
            if (SIDES.stream().allMatch(side -> isSurface(wall.getRelative(side)))) {
                show(SplashKind.POST, front, surfaceAt(wall, way));
                return true;
            }
            final BlockFace left = SIDES.get((SIDES.indexOf(way) + 3) % SIDES.size());
            final BlockFace right = left.getOppositeFace();
            if (isWall(wall.getRelative(left)) && isWall(wall.getRelative(right))
                    && isSurface(front.getRelative(left)) && isSurface(front.getRelative(right))) {
                show(WALL.get(random.nextInt(WALL.size())), front,
                        surfaceAt(front, way).add(way.getDirection().multiply(0.5)));
                return true;
            }
        }
        return false;
    }

    /** The middle of a block at the height of the water around it, looking {@code way}. */
    private static @NotNull Location surfaceAt(@NotNull Block block, @NotNull BlockFace way) {
        return new Location(block.getWorld(), block.getX() + 0.5, block.getY() + SURFACE, block.getZ() + 0.5)
                .setDirection(way.getDirection());
    }

    /** @param water the water in front of it. It is lit like the air there, since it may stand inside a block itself. */
    private void show(@NotNull SplashKind kind, @NotNull Block water, @NotNull Location at) {
        final Block air = water.getRelative(BlockFace.UP);
        splashes.add(new Splash(kind, at.getWorld().spawn(at, ItemDisplay.class, display -> {
            display.setPersistent(false);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setBrightness(new Display.Brightness(air.getLightFromBlocks(), air.getLightFromSky()));
            display.setItemStack(kind.frame(0));
        })));
        sounds.playAt(at, kind.getSound(), SoundCategory.AMBIENT);
    }

    private static boolean isSurface(@NotNull Block block) {
        return block.getType() == Material.WATER && block.getRelative(BlockFace.UP).isEmpty();
    }

    private static boolean isWall(@NotNull Block block) {
        return block.isSolid() && block.getRelative(BlockFace.UP).isSolid();
    }

    private final class Content implements WorldContent {

        @Override
        public void install(@NotNull World world, @NotNull RegionIndex regions, @NotNull WorldContentScope scope) {
            List<BoundingBox> boxes = regions.find("dock", CuboidRegion.class).stream()
                    .map(dock -> BoundingBox.of(dock.getMin(), dock.getMax())).toList();
            if (boxes.isEmpty()) {
                boxes = ships.berths(world).stream().map(Berth::getHull).filter(Objects::nonNull).toList();
            }
            final List<Waters> here = boxes.stream().map(box -> new Waters(world, box.clone().expand(MARGIN, 0, MARGIN)))
                    .toList();
            waters.addAll(here);
            scope.onRelease(() -> {
                waters.removeAll(here);
                splashes.removeIf(splash -> {
                    final boolean gone = splash.display.getWorld().equals(world);
                    if (gone) {
                        splash.display.remove();
                    }
                    return gone;
                });
            });
        }
    }

    /** The water around one dock or ship. */
    @Value
    private static class Waters {
        World world;
        BoundingBox box;

        /** The water block open to the sky of the dock or ship at a place, unless something is over it. */
        @Nullable Block surface(double x, double z) {
            if (x < box.getMinX() || x > box.getMaxX() || z < box.getMinZ() || z > box.getMaxZ()) {
                return null;
            }
            Block block = world.getBlockAt((int) Math.floor(x), (int) Math.ceil(box.getMaxY()), (int) Math.floor(z));
            if (!world.isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                return null;
            }
            while (block.isEmpty() && block.getY() > box.getMinY() - DROP) {
                block = block.getRelative(BlockFace.DOWN);
            }
            return isSurface(block) ? block : null;
        }
    }

    @RequiredArgsConstructor
    private static final class Splash {
        private final SplashKind kind;
        private final ItemDisplay display;
        private int shown;
    }
}
