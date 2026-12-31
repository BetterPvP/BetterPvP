package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Provider;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.clans.world.navigation.Navigators;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.datapoint.RegionTags;
import me.mykindos.betterpvp.core.world.site.ArrivalPoints;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.PointRegion;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * The navigator of a camp whose map places none. They stand between the spot crews land on, where the ground is known to
 * be walkable, and the ship.
 */
@RequiredArgsConstructor
class CampNavigator implements WorldContent {

    private static final double FROM_LANDING = 4;

    private final Provider<Navigators> navigators;

    @Override
    public @NotNull List<SceneSpawn> sceneObjects(@NotNull World world, @NotNull RegionIndex regions) {
        final Optional<PerspectiveRegion> berth = regions.findOne(ShipService.BERTH_POINT, PerspectiveRegion.class);
        final Optional<PerspectiveRegion> landing = regions.findOne(ArrivalPoints.DEFAULT_MARKER, PerspectiveRegion.class);
        if (berth.isEmpty() || landing.isEmpty()
                || !regions.find(ShipService.NAVIGATOR_POINT, PointRegion.class).isEmpty()) {
            return List.of();
        }

        final Location stand = landing.get().getLocation();
        final Vector toShip = berth.get().getLocation().toVector().subtract(stand.toVector()).setY(0).normalize();
        stand.add(toShip.clone().multiply(FROM_LANDING)).setDirection(toShip.multiply(-1));
        return List.of(navigators.get().navigator(stand, RegionTags.of(berth.get()).getString("id", "").trim()));
    }
}
