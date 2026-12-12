package me.mykindos.betterpvp.clans.world.spawn;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.zone.ClanZones;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSites;
import me.mykindos.betterpvp.clans.world.model.Dock;
import me.mykindos.betterpvp.clans.world.model.HumanCannon;
import me.mykindos.betterpvp.clans.world.ship.ShipInteractions;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import me.mykindos.betterpvp.core.world.mapper.RegionIndex;
import me.mykindos.betterpvp.core.world.zone.GlobalBounds;
import me.mykindos.betterpvp.core.world.zone.NoBuildRule;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneRuleContainer;
import me.mykindos.betterpvp.core.world.zone.Zones;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * What stands on Spawn, and the safety it is under. Written against the site rather than a world name, so every copy
 * of Spawn gets the same treatment once there is more than one.
 */
@Singleton
public class Spawn implements WorldContent {

    /** The main spawn, where players go when there is nowhere of their own to be. */
    public static final String SITE_ID = "spawn";

    private final ClientManager clientManager;
    private final ClansSceneObjectFactory clansSceneFactory;
    private final Provider<ShipService> shipService;
    private final Provider<ShipInteractions> shipInteractions;
    private final HumanCannon humanCannon;
    private final WorldContentService contentService;
    private final Clans clans;
    private final WorldSites sites;

    @Inject
    Spawn(@NotNull WorldContentService contentService, @NotNull Clans clans, @NotNull WorldSites sites,
          @NotNull ClientManager clientManager, @NotNull ClansSceneObjectFactory clansSceneFactory,
          @NotNull CannonService cannonService, @NotNull Provider<ShipService> shipService,
          @NotNull Provider<ShipInteractions> shipInteractions) {
        this.clientManager = clientManager;
        this.clansSceneFactory = clansSceneFactory;
        this.shipService = shipService;
        this.shipInteractions = shipInteractions;
        this.humanCannon = new HumanCannon(cannonService);
        this.contentService = contentService;
        this.clans = clans;
        this.sites = sites;
    }

    /**
     * Adds Spawn's content and zones to the worlds of the spawn site.
     */
    public void register() {
        contentService.register(clans, new WorldContentBinding(sites.selector(SITE_ID), this::content));
    }

    private @NotNull List<WorldContent> content() {
        // Residents and props are not listed here: they belong to every world and register themselves, so spawn gets
        // them for the same reason any other place does - somebody drew the markers.
        final Dock dock = new Dock(clientManager, clansSceneFactory, shipService, shipInteractions);
        return List.of(this, dock, this.humanCannon);
    }

    @Override
    public @NotNull List<Zone> zones(@NotNull World world, @NotNull RegionIndex regions) {
        final List<Zone> zones = new ArrayList<>();

        final ZoneRuleContainer rules = new ZoneRuleContainer();
        rules.add(new NoBuildRule(clientManager));

        zones.add(Zone.builder()
                .key(ClanZones.regionKey("spawn"))
                .displayName(Component.text("Spawn"))
                .bounds(GlobalBounds.world(world))
                .tag(Zones.SAFE)
                .priority(ClanZones.SERVER_REGION_PRIORITY)
                .rules(rules)
                .build());

        return zones;
    }
}
