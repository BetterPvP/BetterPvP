package me.mykindos.betterpvp.core.scene.mob;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.scene.command.TestMobCommand;
import me.mykindos.betterpvp.core.scene.mob.faction.FactionRelationListener;
import me.mykindos.betterpvp.core.scene.mob.listener.MobCombatListener;
import me.mykindos.betterpvp.core.scene.mob.listener.MobLifecycleListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Custom mobs: their combat, life cycle and faction relations, and the staff /testmob command.
 */
public final class SceneMobsFeature implements Feature {

    private final MobCombatListener combat;
    private final MobLifecycleListener lifecycle;
    private final FactionRelationListener factions;
    private final TestMobCommand testMobCommand;

    @Inject
    SceneMobsFeature(MobCombatListener combat, MobLifecycleListener lifecycle, FactionRelationListener factions,
                     TestMobCommand testMobCommand) {
        this.combat = combat;
        this.lifecycle = lifecycle;
        this.factions = factions;
        this.testMobCommand = testMobCommand;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(combat, lifecycle, factions);
    }

    @Override
    public Collection<Command> commands() {
        return List.of(testMobCommand);
    }
}
