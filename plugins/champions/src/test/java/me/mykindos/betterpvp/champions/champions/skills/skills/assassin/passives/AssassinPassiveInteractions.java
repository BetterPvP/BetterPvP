package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;

import static org.mockito.Mockito.mock;

/**
 * Builds the ported Assassin passive interactions for tests outside their package, with everything they use mocked.
 */
public final class AssassinPassiveInteractions {

    private AssassinPassiveInteractions() {
    }

    public static RecallInteraction recall(Recall skill, SkillLevelService levels, SkillCosts costs) {
        return new RecallInteraction(skill, levels, costs, mock(ToggleDrops.class), mock(ActorStateStore.class),
                mock(ClientManager.class));
    }

    public static SmokeBombInteraction smokeBomb(SmokeBomb skill, SkillLevelService levels, SkillCosts costs) {
        return new SmokeBombInteraction(skill, levels, costs, mock(ToggleDrops.class), mock(EffectManager.class),
                mock(ActorStateStore.class));
    }
}
