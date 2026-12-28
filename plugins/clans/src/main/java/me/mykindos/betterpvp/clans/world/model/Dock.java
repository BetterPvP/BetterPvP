package me.mykindos.betterpvp.clans.world.model;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.clans.clans.zone.ClanZones;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.clans.world.navigation.Navigators;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.datapoint.RegionTags;
import me.mykindos.betterpvp.core.world.zone.CompositeBounds;
import me.mykindos.betterpvp.core.world.zone.NoBuildRule;
import me.mykindos.betterpvp.core.world.zone.RegionBounds;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneBounds;
import me.mykindos.betterpvp.core.world.zone.ZoneRuleContainer;
import me.mykindos.betterpvp.core.world.zone.Zones;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.datapoints.PointRegion;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class Dock implements WorldContent {

    /** The tag of the zone every dock is under. */
    public static final String ZONE_TAG = "dock";

    private final ClientManager clientManager;
    // A provider, so the ship services are only built once a navigator is spawned
    private final Provider<Navigators> navigators;
    private final boolean safe;

    public Dock(ClientManager clientManager, Provider<Navigators> navigators) {
        this(clientManager, navigators, true);
    }

    /** @param safe whether combat is suppressed on the dock, as it is everywhere but a camp */
    public Dock(ClientManager clientManager, Provider<Navigators> navigators, boolean safe) {
        this.clientManager = clientManager;
        this.navigators = navigators;
        this.safe = safe;
    }

    @Override
    public @NotNull List<Zone> zones(@NotNull World world, @NotNull RegionIndex regions) {
        final List<Zone> zones = new ArrayList<>();

        // Rules
        final ZoneRuleContainer rules = new ZoneRuleContainer();
        rules.add(new NoBuildRule(clientManager));

        // Dock — every 'dock' region is one zone, since they share an identity and a zone is indexed by it.
        final List<ZoneBounds> docks = regions.find("dock", CuboidRegion.class).stream()
                .map(dock -> (ZoneBounds) RegionBounds.of(dock))
                .toList();
        if (!docks.isEmpty()) {
            final Zone.ZoneBuilder dock = Zone.builder()
                    .key(ClanZones.regionKey("dock"))
                    .displayName(Component.text("Dock"))
                    .tag(ZONE_TAG)
                    .bounds(CompositeBounds.of(docks))
                    .priority(ClanZones.SERVER_REGION_PRIORITY + 5)
                    .rules(rules);
            if (safe) {
                dock.tag(Zones.SAFE);
            }
            zones.add(dock.build());
        }

        return zones;
    }

    @Override
    public @NotNull List<SceneSpawn> sceneObjects(@NotNull World world, @NotNull RegionIndex regions) {
        // Only the berth's id is known now. The ship is moored during the same load pass, so it may not exist yet.
        return regions.find(ShipService.NAVIGATOR_POINT, PointRegion.class).stream()
                .map(point -> navigators.get().navigator(point.getLocation(), RegionTags.of(point).getString("ship", "").trim()))
                .toList();
    }
}
