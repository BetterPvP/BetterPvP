package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Iron Will (CLANS-305), the skill-specific override of Fortitude: Fortitude works as its own, but while the knight is
 * below {@code threshold} of their max health each healing step heals {@code multiplier} times as much, so the damage
 * is healed back that much faster. What is left to heal back still caps the total.
 * <p>
 * Only the player with the crystal in their armour gets this; everyone else's Fortitude is Fortitude.
 */
public class IronWillInteraction extends WrappingSkillInteraction<Fortitude> {

    @Getter
    private final double threshold;
    @Getter
    private final double multiplier;
    private final List<SkillInteraction<Fortitude>> background;

    public IronWillInteraction(@NotNull FortitudeInteraction fortitude, double threshold, double multiplier) {
        super(fortitude);
        this.threshold = threshold;
        this.multiplier = multiplier;
        this.background = List.of(fortitude.healer(this::stepMultiplier));
    }

    @Override
    public @NotNull List<SkillInteraction<Fortitude>> getBackground() {
        return background;
    }

    /** @return how many times the normal step the player's next step heals */
    double stepMultiplier(@NotNull Player player) {
        final double max = UtilPlayer.getMaxHealth(player);
        return max > 0 && player.getHealth() / max < threshold ? multiplier : 1.0;
    }
}
