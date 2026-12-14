package me.mykindos.betterpvp.clans.world.spawn;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.model.HumanCannon;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The launcher cannons at Spawn. They are drawn with ModelEngine, so a server without it builds Spawn without them.
 */
@PluginAdapter("Mapper")
@PluginAdapter("ModelEngine")
public final class SpawnCannonFeature extends BaseFeature {

    private final HumanCannon humanCannon;

    @Inject
    SpawnCannonFeature(HumanCannon humanCannon) {
        this.humanCannon = humanCannon;
    }

    @Override
    public void enable() {
        humanCannon.register();
    }
}
