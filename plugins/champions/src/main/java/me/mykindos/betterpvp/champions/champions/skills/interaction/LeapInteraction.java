package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Spike (CLANS-225), click active with a cooldown: Leap.
 * <p>
 * The legacy skill hides its wall kick inside {@code canUse}, a gate method with a side effect, so it fires even
 * while Leap is on cooldown. Here it is explicit: try the wall kick first, which costs energy but starts no cooldown,
 * and only then check the cooldown and leap.
 */
public class LeapInteraction extends SkillInteraction<Leap> {

    public LeapInteraction(@NotNull Leap skill, @NotNull SkillChainService chains, @NotNull CooldownManager cooldowns) {
        super(skill, chains, cooldowns);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (skill.wallKick(player)) {
            return InteractionResult.Success.ADVANCE;
        }

        if (onCooldown(player)) {
            return new InteractionResult.Fail(InteractionResult.FailReason.COOLDOWN);
        }

        skill.doLeap(player, false);
        startCooldown(player, level);
        sendUsed(player, level);
        return InteractionResult.Success.ADVANCE;
    }
}
