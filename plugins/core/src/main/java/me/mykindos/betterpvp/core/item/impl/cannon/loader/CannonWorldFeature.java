package me.mykindos.betterpvp.core.item.impl.cannon.loader;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSelector;

import java.util.List;

/**
 * Puts the cannons players placed back into each world as it loads. Built only where Mapper, which loads world
 * content, and ModelEngine, which draws the cannons, are installed.
 */
@PluginAdapter("Mapper")
@PluginAdapter("ModelEngine")
public final class CannonWorldFeature extends BaseFeature {

    private final Core core;
    private final WorldContentService contentService;
    private final CannonContent content;

    @Inject
    CannonWorldFeature(Core core, WorldContentService contentService, CannonContent content) {
        this.core = core;
        this.contentService = contentService;
        this.content = content;
    }

    @Override
    public void enable() {
        contentService.register(core, new WorldContentBinding(WorldSelector.any(), () -> List.of(content))
                .withRequiresModels(true));
    }
}
