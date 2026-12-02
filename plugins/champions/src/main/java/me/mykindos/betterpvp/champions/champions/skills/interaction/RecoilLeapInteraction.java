package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

/**
 * Spike (CLANS-225): the Recoil Augment's override of Leap. It throws the player backwards, away from where they look.
 * <p>
 * It reuses Leap's wall kick, cooldown and gates, so only the leap itself changes. The base {@link LeapInteraction} is never called
 * for a player holding a Recoil axe, so Leap itself needs no guard.
 */
public class RecoilLeapInteraction extends SkillInteraction<Leap> {

    private static final double STRENGTH = 1.3;

    public RecoilLeapInteraction(@NotNull Leap skill, @NotNull SkillChainService chains,
                                 @NotNull CooldownManager cooldowns) {
        super(skill, chains, cooldowns);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        // The augment only replaces the leap. Wall kick stays, as in LeapInteraction
        if (skill.wallKick(player)) {
            return InteractionResult.Success.ADVANCE;
        }

        if (onCooldown(player)) {
            return new InteractionResult.Fail(InteractionResult.FailReason.COOLDOWN);
        }

        final Vector backwards = player.getLocation().getDirection().multiply(-1);
        backwards.setY(Math.max(backwards.getY(), 0));
        UtilVelocity.velocity(player, null,
                new VelocityData(backwards, STRENGTH, false, 0.0D, 0.4D, 1.0D, true), VelocityType.CUSTOM);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1.5F, 1.0F);
        player.getWorld().spawnParticle(Particle.GUST, player.getLocation(), 1);

        startCooldown(player, level);
        sendUsed(player, level);
        return InteractionResult.Success.ADVANCE;
    }
}
