package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Rewind and Vanishing Act (CLANS-299), the skill-specific overrides of Recall and Smoke Bomb: the skill works as its
 * own, then the assassin's axe skill is made ready. Its cooldown resets, or its charges refill to their maximum
 * ({@link SkillCooldowns#makeReady}).
 * <p>
 * Only the player with the crystal in their armour gets this; everyone else's skill is the skill's own.
 *
 * @param <S> the skill
 */
public class AxeReadyInteraction<S extends Skill> extends WrappingSkillInteraction<S> {

    private final SkillCooldowns cooldowns;

    public AxeReadyInteraction(@NotNull SkillInteraction<S> base, @NotNull SkillCooldowns cooldowns) {
        super(base);
        this.cooldowns = cooldowns;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final InteractionResult result = super.start(player, level, context);
        if (result.isSuccess()) {
            cooldowns.makeReady(player, SkillType.AXE);
        }
        return result;
    }
}
