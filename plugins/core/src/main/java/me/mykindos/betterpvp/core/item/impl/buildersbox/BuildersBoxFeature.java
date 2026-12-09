package me.mykindos.betterpvp.core.item.impl.buildersbox;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The builder's box, which hands out a roll of its loot table when opened. Built only where ModelEngine is installed.
 */
@PluginAdapter("ModelEngine")
public final class BuildersBoxFeature extends BaseFeature {

    @Inject
    BuildersBoxFeature(BuildersBox box) {
        provide().items(box);
    }
}
