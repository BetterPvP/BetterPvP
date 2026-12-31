package me.mykindos.betterpvp.core.world.construction.view;

import lombok.Value;
import me.mykindos.betterpvp.core.world.schematic.SchematicPlacement;
import me.mykindos.betterpvp.structure.Schematic;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/** Somewhere a hoist tower can stand against a build. */
@Value
class HoistSpot {

    /** Along a side, one tower stands for about this many blocks. */
    private static final double SPACING = 6;
    /** How far above and below the build's anchor the ground may be. */
    private static final int GROUND_REACH = 3;
    /** The most the ground may drop under one tower. */
    private static final int SLOPE = 1;
    /** How far behind the face of a wall its highest block may be. */
    private static final int WALL_DEPTH = 3;

    /** The middle of the tower, just above the highest ground under it, looking at the build. */
    Location base;
    /** The lowest ground under it, where its legs start. */
    int ground;
    /** The storeys it takes to overtop the finished wall, as far as nothing is in the way. */
    int storeys;
    /** Where the load is picked up, looking at the build. Null where something is in the way of the load. */
    @Nullable Location load;

    /** Every spot around a build, on all four of its sides, that no block is in the way of. */
    static @NotNull List<HoistSpot> around(@NotNull SchematicPlacement placement) {
        final Map<Long, Integer> tops = new HashMap<>();
        for (Schematic.PlacedBlock block : placement.getBlocks()) {
            tops.merge(column(block.getX(), block.getZ()), block.getY() + 1, Math::max);
        }

        final List<HoistSpot> spots = new ArrayList<>();
        final BoundingBox bounds = placement.blockBounds();
        for (BlockFace side : List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST)) {
            final boolean alongX = side.getModX() == 0;
            final int length = (int) (alongX ? bounds.getWidthX() : bounds.getWidthZ());
            final int count = Math.max(1, (int) Math.round(length / SPACING));
            for (int i = 0; i < count; i++) {
                final int along = (int) (alongX ? bounds.getMinX() : bounds.getMinZ())
                        + (int) Math.round(length * (i + 0.5) / count);
                final HoistSpot spot = at(placement, tops, bounds, side, along);
                if (spot != null && spots.stream().noneMatch(spot::overlaps)) {
                    spots.add(spot);
                }
            }
        }
        return spots;
    }

    /** Against the first wall met from {@code side}, {@code along} blocks into the world on the other axis. */
    private static @Nullable HoistSpot at(@NotNull SchematicPlacement placement, @NotNull Map<Long, Integer> tops,
                                          @NotNull BoundingBox bounds, @NotNull BlockFace side, int along) {
        final boolean alongX = side.getModX() == 0;
        final int outward = side.getModX() + side.getModZ();
        final int depth = (int) (alongX ? bounds.getWidthZ() : bounds.getWidthX());
        final double edge = switch (side) {
            case NORTH -> bounds.getMinZ();
            case SOUTH -> bounds.getMaxZ();
            case WEST -> bounds.getMinX();
            default -> bounds.getMaxX();
        };

        int face = -1;
        int top = Integer.MIN_VALUE;
        for (int in = 0; in < depth && (face < 0 || in < face + WALL_DEPTH); in++) {
            final int across = (int) Math.floor(edge - outward * (in + 0.5));
            for (int beside = along - 1; beside <= along; beside++) {
                final Integer height = tops.get(alongX ? column(beside, across) : column(across, beside));
                if (height != null) {
                    face = face < 0 ? in : face;
                    top = Math.max(top, height);
                }
            }
        }
        if (face < 0) {
            return null;
        }

        final double middle = edge - outward * (face - 1);
        final int anchorY = placement.getAnchor().getBlockY();
        final World world = placement.getWorld();
        final Location base = new Location(world, alongX ? along : middle, 0, alongX ? middle : along);
        base.setDirection(side.getOppositeFace().getDirection());
        final Location load = base.clone().add(side.getDirection().multiply(HoistTower.HOOK_REACH));
        final Location arm = base.clone().add(side.getDirection().multiply(2));
        return on(base, arm, load, anchorY, top);
    }

    /** @param arm the middle of the two blocks the crane's arm reaches over, beside the tower */
    private static @Nullable HoistSpot on(@NotNull Location base, @NotNull Location arm, @NotNull Location load,
                                          int anchorY, int top) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int x = base.getBlockX() - 1; x <= base.getBlockX(); x++) {
            for (int z = base.getBlockZ() - 1; z <= base.getBlockZ(); z++) {
                final OptionalInt ground = ground(base.getWorld(), x, z, anchorY);
                if (ground.isEmpty()) {
                    return null;
                }
                lowest = Math.min(lowest, ground.getAsInt());
                highest = Math.max(highest, ground.getAsInt());
            }
        }
        if (highest - lowest > SLOPE || (highest > lowest && isRaisedByFurniture(base, highest))) {
            return null;
        }

        // The crane on top takes a storey's room too
        int storeys = Math.max(1, Math.ceilDiv(top - lowest, HoistTower.STOREY));
        while (storeys > 0) {
            final int crane = lowest + storeys * HoistTower.STOREY;
            if (isFree(base, highest, crane + HoistTower.STOREY) && isFree(arm, crane, crane + HoistTower.STOREY)) {
                break;
            }
            storeys--;
        }
        if (storeys == 0) {
            return null;
        }

        base.setY(highest);
        final OptionalInt loadGround = ground(load.getWorld(), load.getBlockX(), load.getBlockZ(), anchorY);
        load.setY(loadGround.orElse(0));
        final int hook = lowest + (storeys + 1) * HoistTower.STOREY;
        final boolean liftable = loadGround.isPresent()
                && isFree(load.getWorld(), load.getBlockX(), load.getBlockZ(), loadGround.getAsInt(), hook);
        return new HoistSpot(base, lowest, storeys, liftable ? load : null);
    }

    /** Whether something other than a full block, such as a fence or a chest, makes the ground {@code height} high. */
    private static boolean isRaisedByFurniture(@NotNull Location base, int height) {
        for (int x = base.getBlockX() - 1; x <= base.getBlockX(); x++) {
            for (int z = base.getBlockZ() - 1; z <= base.getBlockZ(); z++) {
                final Block block = base.getWorld().getBlockAt(x, height - 1, z);
                if (!block.isPassable() && !block.getType().isOccluding()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether the two by two blocks around a place are free. */
    private static boolean isFree(@NotNull Location base, int from, int to) {
        for (int x = base.getBlockX() - 1; x <= base.getBlockX(); x++) {
            for (int z = base.getBlockZ() - 1; z <= base.getBlockZ(); z++) {
                if (!isFree(base.getWorld(), x, z, from, to)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isFree(@NotNull World world, int x, int z, int from, int to) {
        for (int y = from; y < to; y++) {
            if (!world.getBlockAt(x, y, z).isPassable()) {
                return false;
            }
        }
        return true;
    }

    /** The first free height above the ground near {@code y}, or empty where it is too far up or down. */
    private static @NotNull OptionalInt ground(@NotNull World world, int x, int z, int y) {
        for (int at = y + GROUND_REACH; at >= y - GROUND_REACH; at--) {
            if (!world.getBlockAt(x, at, z).isPassable()) {
                return at == y + GROUND_REACH ? OptionalInt.empty() : OptionalInt.of(at + 1);
            }
        }
        return OptionalInt.empty();
    }

    private boolean overlaps(@NotNull HoistSpot other) {
        return Math.abs(base.getX() - other.base.getX()) < 2 && Math.abs(base.getZ() - other.base.getZ()) < 2;
    }

    private static long column(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}
