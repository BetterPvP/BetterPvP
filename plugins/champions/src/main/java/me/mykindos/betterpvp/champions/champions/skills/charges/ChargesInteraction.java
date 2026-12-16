package me.mykindos.betterpvp.champions.champions.skills.charges;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A cooldown skill that pays each use with one of its {@link SkillCharges} instead of waiting out its cooldown: the
 * skill's own behaviour, gates and energy are unchanged. How many charges it holds is its
 * {@link me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat#CHARGES} stat, which the override that
 * installs this raises ({@code ChargeOverrides.extraCharges}).
 *
 * @param <S> the skill
 */
public class ChargesInteraction<S extends Skill> extends WrappingSkillInteraction<S> {

    private final SkillCharges charges;

    @AssistedInject
    public ChargesInteraction(@Assisted @NotNull SkillInteraction<S> base, @NotNull SkillCharges charges) {
        super(base);
        this.charges = charges;
    }

    /** Builds the charge-paying behaviour around a skill's own. */
    @AssistedFactory
    public interface Factory<S extends Skill> {
        @NotNull ChargesInteraction<S> create(@NotNull SkillInteraction<S> base);
    }

    @Override
    protected @NotNull SkillCosts.Outcome payCosts(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
        return charges.pay(player, skill, level);
    }
}
