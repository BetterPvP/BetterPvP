package me.mykindos.betterpvp.core.mob.bars;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The damage numbers that float off mobs as they are hit.
 */
@PluginAdapter("Golem")
@PluginAdapter("PacketEvents")
public final class DamageNumbersFeature extends BaseFeature {

    @Inject
    DamageNumbersFeature(DamageIndicatorListener damageIndicatorListener) {
        listen(damageIndicatorListener);
    }
}
