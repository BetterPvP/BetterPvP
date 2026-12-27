package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;
import me.mykindos.betterpvp.core.world.construction.BuildZones;
import me.mykindos.betterpvp.core.world.construction.view.StructureViews;
import me.mykindos.betterpvp.core.world.settler.presence.SettlerPresence;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSites;
import me.mykindos.betterpvp.clans.world.camp.hall.Steward;
import me.mykindos.betterpvp.clans.world.camp.protection.CampGrounds;
import me.mykindos.betterpvp.clans.world.camp.settler.StarterCrew;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.DockArrivals;
import me.mykindos.betterpvp.clans.world.camp.storage.LockboxReturn;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.clans.world.camp.structure.StartingCamp;
import me.mykindos.betterpvp.clans.world.model.Dock;
import me.mykindos.betterpvp.clans.world.ship.ShipInteractions;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * What stands in a camp. Bound to the site rather than to a world name, so every clan's copy gets the same treatment
 * however many of them are open at once.
 * <p>
 * A dock, the build zones the skin marks out, whatever structures the clan has raised, and its settlers. A camp is
 * somewhere a clan builds, so it is deliberately not put under the building rules that a landmark is.
 */
@Singleton
public class CampContent {

    private final ClientManager clientManager;
    private final ClansSceneObjectFactory clansSceneFactory;
    private final Provider<ShipService> shipService;
    private final Provider<ShipInteractions> shipInteractions;
    private final WorldContent structures;
    private final WorldContent settlers;
    private final LockboxReturn lockboxReturn;
    private final StarterCrew starterCrew;
    private final WorldContent steward;
    private final WorldContent arrivals;
    private final WorldContent buildZones = new BuildZones();
    private final StartingCamp startingCamp;
    private final CampGrounds grounds;
    private final WorldContentService contentService;
    private final Clans clans;
    private final WorldSites sites;

    @Inject
    CampContent(@NotNull WorldContentService contentService, @NotNull Clans clans, @NotNull WorldSites sites,
                @NotNull ClientManager clientManager, @NotNull ClansSceneObjectFactory clansSceneFactory,
                @NotNull StructureViews views, @NotNull CampConstruction construction,
                @NotNull CampStructures campStructures, @NotNull StartingCamp startingCamp,
                @NotNull CampGrounds grounds, @NotNull SettlerPresence settlerPresence,
                @NotNull StarterCrew starterCrew, @NotNull Steward steward,
                @NotNull DockArrivals arrivals, @NotNull LockboxReturn lockboxReturn,
                @NotNull Provider<ShipService> shipService, @NotNull Provider<ShipInteractions> shipInteractions) {
        this.clientManager = clientManager;
        this.clansSceneFactory = clansSceneFactory;
        this.shipService = shipService;
        this.shipInteractions = shipInteractions;
        this.structures = views.content();
        this.settlers = settlerPresence.content();
        this.lockboxReturn = lockboxReturn;
        this.starterCrew = starterCrew;
        this.steward = steward.content();
        this.arrivals = arrivals.content();
        this.startingCamp = startingCamp;
        this.grounds = grounds;
        this.contentService = contentService;
        this.clans = clans;
        this.sites = sites;
    }

    /**
     * Adds what stands in a camp to the content of every camp world.
     */
    public void register() {
        contentService.register(clans, new WorldContentBinding(sites.selector(Camps.SITE_ID), this::content));
    }

    private @NotNull List<WorldContent> content() {
        return List.of(grounds, new Dock(clientManager, clansSceneFactory, shipService, shipInteractions, false), buildZones, startingCamp, starterCrew,
                structures, lockboxReturn, settlers, steward, arrivals);
    }
}
