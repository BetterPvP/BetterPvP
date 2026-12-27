package me.mykindos.betterpvp.core.mob.bars;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Health bars above modelled mobs, kept up to date as they take damage and removed when they die or unload.
 */
@PluginAdapter("Golem")
public final class MobHealthBarsFeature extends BaseFeature {

    @Inject
    MobHealthBarsFeature(HealthBarListener healthBarListener) {
        listen(healthBarListener);
    }
}
