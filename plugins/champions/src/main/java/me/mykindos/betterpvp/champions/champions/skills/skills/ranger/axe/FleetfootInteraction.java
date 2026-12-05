package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.jetbrains.annotations.NotNull;

/**
 * Fleetfoot (CLANS-301), the skill-specific override of Agility: it gives Speed at {@code speed-level} (IV) instead of
 * the skill's own (III). Everything else, its duration, damage reduction and missed swings, is Agility's.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Agility is Agility.
 */
public class FleetfootInteraction extends AgilityInteraction {

    private final int speedLevel;

    @AssistedInject
    public FleetfootInteraction(@Assisted @NotNull AgilityInteraction agility, @NotNull SkillLevelService levels,
                                @NotNull SkillCosts costs, @NotNull EffectManager effects,
                                @NotNull ActorStateStore state, @Assisted int speedLevel) {
        super(agility.getSkill(), levels, costs, effects, state);
        this.speedLevel = speedLevel;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull FleetfootInteraction create(@NotNull AgilityInteraction agility, int speedLevel);
    }

    /** @return the level of Speed it gives */
    public int getSpeedLevel() {
        return speedLevel;
    }

    @Override
    protected int speedStrength(int level) {
        return speedLevel;
    }
}
