package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.TeleportRules;

import static org.mockito.Mockito.mock;

/**
 * Builds the ported Assassin sword interactions for tests outside their package, with everything they use mocked.
 */
public final class AssassinSwordInteractions {

    private AssassinSwordInteractions() {
    }

    public static SlashInteraction slash(Slash skill, SkillLevelService levels, SkillCosts costs,
                                         CooldownManager cooldowns) {
        return new SlashInteraction(skill, levels, costs, mock(TeleportRules.class), mock(DamageEventProcessor.class),
                cooldowns);
    }
}
