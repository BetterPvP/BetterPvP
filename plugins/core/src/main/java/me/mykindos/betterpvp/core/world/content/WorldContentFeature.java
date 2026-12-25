package me.mykindos.betterpvp.core.world.content;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.schematic.StructureModels;

import java.util.List;

/**
 * Loads each world's content from its Mapper data as the world loads. Built only where Mapper is installed.
 */
@PluginAdapter("Mapper")
public final class WorldContentFeature extends BaseFeature {

    private final Core core;
    private final WorldContentService contentService;

    @Inject
    WorldContentFeature(Core core, WorldContentService contentService, WorldContentListener listener) {
        this.core = core;
        this.contentService = contentService;
        listen(listener);
    }

    @Override
    public void enable() {
        contentService.register(core, new WorldContentBinding(WorldSelector.any(), () -> List.of(new StructureModels())));
    }
}
