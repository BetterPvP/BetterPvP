package me.mykindos.betterpvp.clans.world.mine;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * The training mine's NPC, which hands out the starter pickaxe and trades ore for a kit.
 */
public final class TrainingMineFeature implements Feature {

    @Inject
    TrainingMineFeature(TrainingMineNpc npc) {
        // The NPC registers its interaction when built, so taking it is all it needs
    }
}
