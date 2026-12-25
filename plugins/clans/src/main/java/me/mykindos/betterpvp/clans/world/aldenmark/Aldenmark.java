package me.mykindos.betterpvp.clans.world.aldenmark;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSites;
import me.mykindos.betterpvp.clans.world.model.Dock;
import me.mykindos.betterpvp.clans.world.ship.ShipInteractions;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * What stands on Aldenmark. Which world that is comes from the site catalogue, so the place and its contents are
 * configured in one file rather than two.
 */
@Singleton
public class Aldenmark {

    private static final String SITE = "aldenmark";

    private final Dock dock;
    private final WorldContentService contentService;
    private final Clans clans;
    private final WorldSites sites;

    @Inject
    Aldenmark(@NotNull WorldContentService contentService, @NotNull Clans clans, @NotNull WorldSites sites,
              @NotNull ClientManager clientManager, @NotNull ClansSceneObjectFactory clansSceneFactory,
              @NotNull Provider<ShipService> shipService, @NotNull Provider<ShipInteractions> shipInteractions) {
        this.dock = new Dock(clientManager, clansSceneFactory, shipService, shipInteractions);
        this.contentService = contentService;
        this.clans = clans;
        this.sites = sites;
    }

    /**
     * Adds Aldenmark's dock to the content of its world.
     */
    public void register() {
        contentService.register(clans, new WorldContentBinding(sites.selector(SITE), this::content).withRequiresModels(true));
    }

    private @NotNull List<WorldContent> content() {
        return List.of(this.dock);
    }
}
