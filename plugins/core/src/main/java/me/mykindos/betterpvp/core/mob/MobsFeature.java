package me.mykindos.betterpvp.core.mob;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/** Hits on and by the mobs that Golem runs, and clearing out those that a world was saved with. */
@PluginAdapter("Golem")
public final class MobsFeature extends BaseFeature {

    @Inject
    MobsFeature(MobCombat combat, MobPoison poison, LeftOverMobs leftOverMobs) {
        listen(combat, poison, leftOverMobs);
    }
}
