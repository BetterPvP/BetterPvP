package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Springheel (CLANS-299), the skill-specific override of Leap: the leap launches the assassin faster, by the augment's
 * {@code velocity-increase}. The wall kick, the cooldown and the energy are Leap's own.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Leap is Leap.
 */
public class SpringheelInteraction extends WrappingSkillInteraction<Leap> {

    private final LeapInteraction leap;

    /** How much stronger than Leap's own the leap is, such as 1.5. */
    @Getter
    private final double strength;

    public SpringheelInteraction(@NotNull LeapInteraction leap, double velocityIncrease) {
        super(leap);
        this.leap = leap;
        this.strength = 1 + velocityIncrease;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        leap.doLeap(player, false, strength);
        return InteractionResult.Success.ADVANCE;
    }
}
