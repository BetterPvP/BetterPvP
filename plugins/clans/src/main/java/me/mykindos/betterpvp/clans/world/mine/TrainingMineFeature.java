package me.mykindos.betterpvp.clans.world.mine;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The training mine's NPC, which hands out the starter pickaxe and trades ore for a kit.
 */
public final class TrainingMineFeature extends BaseFeature {

    @Inject
    TrainingMineFeature(TrainingMineNpc npc) {
        // The NPC registers its interaction when built, so taking it is all it needs
    }
}
