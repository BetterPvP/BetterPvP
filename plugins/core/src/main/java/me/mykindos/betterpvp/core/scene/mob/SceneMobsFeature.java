package me.mykindos.betterpvp.core.scene.mob;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.scene.command.TestMobCommand;
import me.mykindos.betterpvp.core.scene.mob.faction.FactionRelationListener;
import me.mykindos.betterpvp.core.scene.mob.listener.MobCombatListener;
import me.mykindos.betterpvp.core.scene.mob.listener.MobLifecycleListener;

/**
 * Custom mobs: their combat, life cycle and faction relations, and the staff /testmob command.
 */
public final class SceneMobsFeature extends BaseFeature {

    @Inject
    SceneMobsFeature(MobCombatListener combat, MobLifecycleListener lifecycle, FactionRelationListener factions,
                     TestMobCommand testMobCommand) {
        listen(combat, lifecycle, factions);
        command(testMobCommand);
    }
}
