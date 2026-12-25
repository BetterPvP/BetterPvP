package me.mykindos.betterpvp.core.world.content;

import dev.brauw.golem.api.ModelsLoadedEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Tells {@link WorldContentService} each time Golem has read its models, which covers both the first
 * load and every reload.
 */
@Singleton
public class ModelContentListener implements Listener {

    private final WorldContentService contentService;

    @Inject
    ModelContentListener(@NotNull WorldContentService contentService) {
        this.contentService = contentService;
    }

    @EventHandler
    public void onModelsLoaded(@NotNull ModelsLoadedEvent event) {
        contentService.modelsReady();
    }
}
