package me.mykindos.betterpvp.clans.world.resource;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * Resource nodes placed from Mapper markers in every world.
 */
@PluginAdapter("Mapper")
public final class ResourceNodeContentFeature implements Feature {

    private final ResourceNodeContent content;

    @Inject
    ResourceNodeContentFeature(ResourceNodeContent content) {
        this.content = content;
    }

    @Override
    public void enable() {
        content.register();
    }

}
