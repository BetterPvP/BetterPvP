package me.mykindos.betterpvp.core.item.impl.buildersbox;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;

/**
 * The builder's box, which hands out a roll of its loot table when opened. Built only where ModelEngine is installed.
 */
@PluginAdapter("ModelEngine")
public final class BuildersBoxFeature implements Feature {

    private final BuildersBox box;

    @Inject
    BuildersBoxFeature(BuildersBox box) {
        this.box = box;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(box).build();
    }
}
