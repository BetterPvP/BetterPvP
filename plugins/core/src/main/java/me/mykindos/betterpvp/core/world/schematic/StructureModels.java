package me.mykindos.betterpvp.core.world.schematic;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.scene.SceneObject;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.Region;
import me.mykindos.betterpvp.placedmodel.PlacedModel;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The models that builders placed on a structure, which are data-points in its file. They stand where the structure
 * does, and their markers are never saved with the world.
 */
@CustomLog
public final class StructureModels implements WorldContent {

    /** Those of structures whose data-points were handed to the world, such as ships. */
    @Override
    public @NotNull List<SceneSpawn> sceneObjects(@NotNull World world, @NotNull RegionIndex regions) {
        return of(regions.find(PlacedModel.DATAPOINT, PerspectiveRegion.class));
    }

    /** The models among the data-points of a structure. */
    public static @NotNull List<SceneSpawn> of(@NotNull Collection<? extends Region> markers) {
        return markers.stream().filter(marker -> marker.getName().equals(PlacedModel.DATAPOINT))
                .flatMap(marker -> spawnOf(marker).stream())
                .toList();
    }

    private static Optional<SceneSpawn> spawnOf(Region marker) {
        final Optional<SceneSpawn> spawn = marker instanceof PerspectiveRegion point
                ? PlacedModel.ofTags(point.getOptions().getTags()).map(model -> new SceneSpawn(new Model(), point.getLocation(), model::place))
                : Optional.empty();
        if (spawn.isEmpty()) {
            log.warn("Skipped a model on a structure, since its data-point can't be read: {}", marker.getOptions().getTags()).submit();
        }
        return spawn;
    }

    private static final class Model extends SceneObject {
    }
}
