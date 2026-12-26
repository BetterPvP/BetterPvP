package me.mykindos.betterpvp.clans.world.camp.storage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Value;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureShapes;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.datapoints.Region;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the chests carrying a point of one name sit in a structure's build as it stands. Worked out once for each stage and position of a structure.
 */
@Singleton
public class ChestPoints {

    private final StructureShapes shapes;
    private final Map<String, List<Point>> found = new ConcurrentHashMap<>();

    @Inject
    ChestPoints(@NotNull StructureShapes shapes) {
        this.shapes = shapes;
    }

    /** The chests marked {@code marker} in {@code structure}'s build, in the order the build lists its points. */
    public @NotNull List<CampChest> find(@NotNull World world, @NotNull PlacedStructure structure,
                                         @NotNull String marker) {
        final String key = world.getName() + ":" + structure.getId() + ":" + structure.getStage() + ":"
                + structure.getPosition() + ":" + marker;
        final List<Point> points = found.computeIfAbsent(key, unused -> points(world, structure, marker));
        final List<CampChest> chests = new ArrayList<>(points.size());
        for (Point point : points) {
            chests.add(new CampChest(structure, point.getX(), point.getY(), point.getZ()));
        }
        return chests;
    }

    private @NotNull List<Point> points(@NotNull World world, @NotNull PlacedStructure structure,
                                        @NotNull String marker) {
        final List<Point> points = new ArrayList<>();
        shapes.placementOf(world, structure).ifPresent(placement -> {
            for (Region region : placement.markers()) {
                if (marker.equalsIgnoreCase(region.getName()) && region instanceof PointRegion point) {
                    points.add(new Point(point.getLocation().getBlockX(), point.getLocation().getBlockY(),
                            point.getLocation().getBlockZ()));
                }
            }
        });
        return List.copyOf(points);
    }

    @Value
    private static class Point {
        int x;
        int y;
        int z;
    }
}
