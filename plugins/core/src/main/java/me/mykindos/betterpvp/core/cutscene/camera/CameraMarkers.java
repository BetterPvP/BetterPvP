package me.mykindos.betterpvp.core.cutscene.camera;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.utilities.WorldDatapoints;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves a beat's camera id to a place in a world.
 * <p>
 * A camera angle is one {@code camera} data-point authored as a perspective marker - the facing is the shot, so a plain
 * point would lose half of it - carrying an {@code id:} tag that beats refer to. Ids are namespaced by convention
 * ({@code id:whats_new/harbour}) so two cutscenes may both have a "harbour" without colliding.
 * <p>
 * Indexed per world and cached, because the same cutscene is expected to run in every world cloned from a template and
 * each of those has its own copy of the markers. A world with no data-points reads as an empty
 * index rather than an error, which is the normal case for most worlds on the server.
 */
@Singleton
@CustomLog
public class CameraMarkers implements Reloadable {

    /** The data-point every camera angle is authored as. */
    public static final String CAMERA_POINT = "camera";

    private final Map<UUID, Map<String, PerspectiveRegion>> byWorld = new ConcurrentHashMap<>();

    @Inject
    CameraMarkers() {
    }

    /**
     * @param cameraId the marker's {@code id:} tag, case-insensitive
     * @return where the camera sits and which way it looks, if that world declares the marker
     */
    public @NotNull Optional<Location> find(@NotNull World world, @NotNull String cameraId) {
        final PerspectiveRegion marker = index(world).get(cameraId.toLowerCase(java.util.Locale.ROOT));
        return marker == null ? Optional.empty() : Optional.of(marker.getLocation());
    }

    public @NotNull Optional<CameraPose> pose(@NotNull World world, @NotNull String cameraId) {
        return find(world, cameraId).map(CameraPose::of);
    }

    /** Every camera id this world declares - what {@code /cutscene markers} lists and the validator checks against. */
    public @NotNull Set<String> ids(@NotNull World world) {
        return Set.copyOf(index(world).keySet());
    }

    @Override
    public void reload() {
        byWorld.clear();
    }

    /** Drops one world's cached markers, for a builder who has just re-saved its data-points. */
    public void invalidate(@NotNull World world) {
        byWorld.remove(world.getUID());
    }

    private @NotNull Map<String, PerspectiveRegion> index(@NotNull World world) {
        return byWorld.computeIfAbsent(world.getUID(), key -> build(world));
    }

    private @NotNull Map<String, PerspectiveRegion> build(@NotNull World world) {
        return WorldDatapoints.readRegions(world)
                .map(regions -> RegionIndex.of(world, regions).byId(CAMERA_POINT, PerspectiveRegion.class))
                .orElseGet(Map::of);
    }
}
