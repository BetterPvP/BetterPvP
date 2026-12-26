package me.mykindos.betterpvp.clans.world.veloran.gateway;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.zone.ClanZones;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.world.mapper.RegionIndex;
import me.mykindos.betterpvp.core.world.zone.NoBuildRule;
import me.mykindos.betterpvp.core.world.zone.RegionBounds;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneRuleContainer;
import me.mykindos.betterpvp.core.world.zone.Zones;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscovery;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.TextDisplay;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * <b>The Sundered Gate</b> — Veloran's one and only entrance: a vast, dark, near-consumed portal torn open at Fields.
 * <p>
 * A self-contained {@link WorldContent}: from the single {@link #REGION_NAME} Mapper cuboid it contributes its
 * capability {@link #zones zone} (carved out of the surrounding Fields region) and its portal {@link #sceneObjects
 * prop}, both resolved from the same volume so the protected area and the teleport trigger are guaranteed identical.
 * It owns its own {@link GatewayPropFactory}, so the loaders that install it never see a factory.
 */
@CustomLog
@Singleton
public class SunderedGate implements WorldContent {

    /** Mapper cuboid data-point that defines the generic area */
    public static final String REGION_NAME = "clans:gateway_sundered";

    /** Portal cuboid region that defines the portal volume (the gate's bounds and teleport trigger). */
    public static final String PORTAL_NAME = "clans:gateway_sundered_portal";

    /** Portal perspective region that defines the portal text display entity. */
    public static final String PORTAL_MARKER_NAME = "clans:gateway_sundered_portal_marker";

    /** Tag marking the zone (and prop) as the gateway. */
    public static final String TAG = "gateway";

    /** Stable zone identity, keyed consistently with the other clans server-region zones. */
    public static final Key ZONE_KEY = ClanZones.regionKey("The Sundered Gate");

    /** Ominous label rendered floating above the portal. */
    public static final Component LABEL = Component.text("The Sundered Gate", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD);

    private final Clans clans;
    private final GatewayPropFactory propFactory;
    private final ClientManager clientManager;

    @Inject
    SunderedGate(Clans clans, GatewayPropFactory propFactory, ClientManager clientManager) {
        this.clans = clans;
        this.propFactory = propFactory;
        this.clientManager = clientManager;
    }

    @Override
    public @NotNull List<Zone> zones(@NotNull World world, @NotNull RegionIndex regions) {
        return regions.findOne(REGION_NAME, CuboidRegion.class)
                .map(cuboid -> List.of(buildZone(cuboid)))
                .orElseGet(() -> {
                    log.warn("The Sundered Gate has no '{}' Mapper cuboid - zone not loaded", REGION_NAME).submit();
                    return List.of();
                });
    }

    @Override
    public @NotNull List<SceneSpawn> sceneObjects(@NotNull World world, @NotNull RegionIndex regions) {
        final Optional<CuboidRegion> portalRegion = regions.findOne(PORTAL_NAME, CuboidRegion.class);
        if (portalRegion.isEmpty()) {
            log.warn("The Sundered Gate has no '{}' Mapper perspective region - portal not spawned", PORTAL_NAME).submit();
            return List.of();
        }

        final Optional<PerspectiveRegion> markerRegion = regions.findOne(PORTAL_MARKER_NAME, PerspectiveRegion.class);
        if (markerRegion.isEmpty()) {
            log.warn("The Sundered Gate has no '{}' Mapper perspective region - portal label not spawned", PORTAL_MARKER_NAME).submit();
            return List.of();
        }

        final Location markerLocation = markerRegion.get().getLocation();
        final GatewayProp prop = new GatewayProp(propFactory,
                clans,
                clientManager,
                markerLocation,
                portalRegion.get(),
                LABEL);
        // Chunk-managed: the label entity is (re)spawned by this factory whenever the gate's chunk loads, so the portal
        // survives players leaving and returning to Veloran instead of vanishing on the first chunk unload.
        return List.of(new SceneSpawn(prop, markerLocation, this::spawnLabelEntity));
    }

    /**
     * Builds the gate's capability zone: a sub-zone that out-ranks the surrounding Fields region on overlap and is
     * {@link Zones#NO_BUILD protected} so the portal structure can't be griefed.
     */
    private Zone buildZone(@NotNull CuboidRegion cuboid) {
        final ZoneRuleContainer rules = new ZoneRuleContainer();
        rules.add(new NoBuildRule(clientManager));

        return Zone.builder()
                .key(ZONE_KEY)
                .displayName(LABEL)
                .bounds(RegionBounds.of(cuboid))
                // Sits inside Fields - must out-rank it (and the other server regions) on overlap.
                .priority(ClanZones.SERVER_REGION_PRIORITY + 5)
                .tag(TAG)
                .tag(Zones.NO_BUILD)
                .rules(rules)
                // Defaults render "Area Discovered" / the zone name / an "Unlocked area" line with a chime.
                .discovery(ZoneDiscovery.builder().build())
                .build();
    }

    /** Spawns the backing label entity at the given anchor; called on every materialization of the gate. */
    private TextDisplay spawnLabelEntity(@NotNull Location labelLocation) {
        return labelLocation.getWorld().spawn(labelLocation, TextDisplay.class);
    }
}
