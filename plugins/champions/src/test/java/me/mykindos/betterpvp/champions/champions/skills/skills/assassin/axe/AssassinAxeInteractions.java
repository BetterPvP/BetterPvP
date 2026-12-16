package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;

import static org.mockito.Mockito.mock;

/**
 * Builds the ported Assassin axe interactions for tests outside their package, with everything they use mocked.
 */
public final class AssassinAxeInteractions {

    private AssassinAxeInteractions() {
    }

    public static BlinkInteraction blink(Blink skill, SkillLevelService levels, SkillCosts costs) {
        return new BlinkInteraction(skill, levels, costs, mock(Champions.class), mock(TeleportRules.class),
                mock(CooldownManager.class), mock(ActorStateStore.class));
    }

    public static LeapInteraction leap(Leap skill, SkillLevelService levels, SkillCosts costs) {
        return new LeapInteraction(skill, levels, costs, mock(TaskScheduler.class), mock(EffectManager.class),
                mock(EnergyService.class), mock(CooldownManager.class));
    }
}
