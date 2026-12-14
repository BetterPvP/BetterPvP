package me.mykindos.betterpvp.champions.item.augment.override;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import org.jetbrains.annotations.NotNull;

/**
 * Concentrated (CLANS-220), a generic override for area skills: a smaller area that hits harder. The skill does what
 * it always does; what changes is its radius and its damage and healing, which the override's stat change sets for
 * the player it applies to ({@link GenericOverrides#concentrated}). The wrapper is what puts that player on a
 * behaviour of their own, so a crystal swap is a clean switch-over like every other override.
 *
 * @param <S> the skill
 */
public class ConcentratedInteraction<S extends Skill> extends WrappingSkillInteraction<S> {

    public ConcentratedInteraction(@NotNull SkillInteraction<S> base) {
        super(base);
    }
}
