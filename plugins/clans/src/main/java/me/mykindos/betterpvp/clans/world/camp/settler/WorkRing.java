package me.mykindos.betterpvp.clans.world.camp.settler;

import me.mykindos.betterpvp.core.utilities.block.Footing;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The ground around a structure where its crew works. Spots lie on a rectangle outside the structure's bounds, spread
 * so that any number of settlers stands apart, and the way to a spot follows the rectangle instead of cutting through
 * the structure.
 */
final class WorkRing {

    /** Further out than a trip's arrival radius, so a settler that stops short of its spot is still outside. */
    private static final double DISTANCE = 2.5;
    private static final double MIN_GAP = 1.5;
    /** Steps of this share of a circle never bunch up, however many are taken. */
    private static final double GOLDEN_RATIO = 0.618034;
    private static final int GROUND_SEARCH = 4;

    private final World world;
    private final BoundingBox structure;
    private final BoundingBox ring;
    private final int groundY;
    private final double width;
    private final double length;
    private final double perimeter;

    /** @param groundY the height settlers stand at around the structure */
    WorkRing(@NotNull World world, @NotNull BoundingBox structure, int groundY) {
        this.groundY = groundY;
        this.world = world;
        this.structure = structure;
        this.ring = structure.clone().expand(DISTANCE, 0, DISTANCE);
        this.width = ring.getWidthX();
        this.length = ring.getWidthZ();
        this.perimeter = 2 * (width + length);
    }

    /**
     * The way from {@code from} to the spot of the crew member at {@code index}, ending at the spot and facing the
     * structure. A spot does not depend on how many others there are. Empty if there is no ground to stand on, or no way
     * around the structure on dry ground.
     */
    @NotNull List<Location> way(@NotNull Location from, int index) {
        final List<Double> spots = new ArrayList<>();
        for (int member = 0; member <= index; member++) {
            final Optional<Double> spot = freeSpot(member * GOLDEN_RATIO % 1 * perimeter, spots);
            if (spot.isEmpty()) {
                return List.of();
            }
            spots.add(spot.get());
        }
        final double end = spots.getLast();
        final Location spot = ground(point(end)).orElseThrow();
        final Vector towards = closestOnStructure(spot).subtract(spot.toVector());
        spot.setDirection(towards.setY(0));

        final double start = along(from);
        final double ahead = ((end - start) % perimeter + perimeter) % perimeter;
        final boolean forward = ahead <= perimeter / 2;
        return around(from, start, spot, ahead, forward)
                .or(() -> around(from, start, spot, ahead, !forward))
                .orElseGet(List::of);
    }

    /** The closest place to {@code wanted} on the ring with ground to stand on, away from every spot in {@code taken}. */
    private @NotNull Optional<Double> freeSpot(double wanted, @NotNull List<Double> taken) {
        for (int step = 0; step <= perimeter / 2; step++) {
            for (int side = 1; side >= -1; side -= 2) {
                final double at = Math.floorMod((long) Math.floor(wanted) + (long) side * step, (long) perimeter);
                final Location spot = ground(point(at)).orElse(null);
                if (spot != null && taken.stream().map(this::point)
                        .allMatch(other -> horizontal(other, spot) >= MIN_GAP)) {
                    return Optional.of(at);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * The way to {@code spot}, which lies {@code ahead} blocks further round the ring than {@code start}, past the
     * corners on one side of the structure. Empty if a corner it has to pass has no ground.
     */
    private @NotNull Optional<List<Location>> around(@NotNull Location from, double start, @NotNull Location spot,
                                                     double ahead, boolean forward) {
        final double distance = forward ? ahead : perimeter - ahead;
        final List<Double> passed = new ArrayList<>(List.of(0.0, width, width + length, 2 * width + length));
        passed.replaceAll(corner -> ((forward ? corner - start : start - corner) % perimeter + perimeter) % perimeter);
        passed.removeIf(corner -> corner >= distance);
        passed.sort(null);

        final List<Location> way = new ArrayList<>();
        for (double corner : passed) {
            way.add(point(forward ? start + corner : start - corner));
        }
        way.add(spot);
        while (way.size() > 1 && clear(from, way.get(1))) {
            way.removeFirst();
        }
        for (int i = 0; i < way.size() - 1; i++) {
            final Optional<Location> corner = ground(way.get(i));
            if (corner.isEmpty()) {
                return Optional.empty();
            }
            way.set(i, corner.get());
        }
        return Optional.of(way);
    }

    /** How far round the ring the place closest to {@code from} is. */
    private double along(@NotNull Location from) {
        double best = 0;
        for (double at = 0; at < perimeter; at++) {
            if (horizontal(point(at), from) < horizontal(point(best), from)) {
                best = at;
            }
        }
        return best;
    }

    private boolean clear(@NotNull Location from, @NotNull Location to) {
        final BoundingBox flat = new BoundingBox(structure.getMinX(), -1, structure.getMinZ(),
                structure.getMaxX(), 1, structure.getMaxZ()).expand(0.5, 0, 0.5);
        final Vector start = from.toVector().setY(0);
        final Vector line = to.toVector().setY(0).subtract(start);
        return !flat.contains(start)
                && (line.isZero() || flat.rayTrace(start, line, line.length()) == null);
    }

    private @NotNull Optional<Location> ground(@NotNull Location point) {
        final OptionalInt feet = Footing.standingHeight(world, point.getBlockX(), point.getBlockY(), point.getBlockZ(),
                GROUND_SEARCH, GROUND_SEARCH);
        if (feet.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Location(world, point.getBlockX() + 0.5, feet.getAsInt(), point.getBlockZ() + 0.5));
    }

    /** The place {@code at} blocks round the ring from its lowest corner. */
    private @NotNull Location point(double at) {
        final double round = (at % perimeter + perimeter) % perimeter;
        if (round < width) {
            return new Location(world, ring.getMinX() + round, groundY, ring.getMinZ());
        }
        if (round < width + length) {
            return new Location(world, ring.getMaxX(), groundY, ring.getMinZ() + round - width);
        }
        if (round < 2 * width + length) {
            return new Location(world, ring.getMaxX() - (round - width - length), groundY, ring.getMaxZ());
        }
        return new Location(world, ring.getMinX(), groundY, ring.getMaxZ() - (round - 2 * width - length));
    }

    private @NotNull Vector closestOnStructure(@NotNull Location spot) {
        return new Vector(Math.clamp(spot.getX(), structure.getMinX(), structure.getMaxX()), spot.getY(),
                Math.clamp(spot.getZ(), structure.getMinZ(), structure.getMaxZ()));
    }

    private static double horizontal(@NotNull Location first, @NotNull Location second) {
        return Math.hypot(first.getX() - second.getX(), first.getZ() - second.getZ());
    }
}
