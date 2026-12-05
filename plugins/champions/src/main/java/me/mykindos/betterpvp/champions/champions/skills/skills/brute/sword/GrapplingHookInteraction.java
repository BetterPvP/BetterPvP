package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

/**
 * Grappling Hook (CLANS-228), the skill-specific override of Flesh Hook: the hook pulls the brute to what it hits
 * instead of pulling the enemy to them. An enemy it catches still takes Flesh Hook's damage; a hook that strikes a
 * block, the side of a wall or a ceiling as much as the ground, pulls the brute to the point it struck and deals
 * nothing. The brute takes no fall damage until they next touch the ground.
 * <p>
 * The charge, the throw, the cooldown and the projectile augments are Flesh Hook's own; only what a hook does when it
 * lands changes. Only the player with the crystal in their held sword gets this; everyone else's Flesh Hook is Flesh
 * Hook.
 */
public class GrapplingHookInteraction extends FleshHookInteraction {

    /** The strongest pull, so a long grapple doesn't fling the brute past what they hooked. */
    static final double MAX_PULL = 2.5;

    public GrapplingHookInteraction(@NotNull FleshHookInteraction fleshHook) {
        super(fleshHook);
    }

    @Override
    protected void caught(@NotNull Hook hook, @NotNull LivingEntity hit, double damage) {
        pull(hook.getCaster(), hit.getLocation());
        damage(hook, hit, damage);
    }

    @Override
    protected void grounded(@NotNull Hook hook, @NotNull Location location) {
        pull(hook.getCaster(), location);
        new SoundEffect(Sound.BLOCK_CHAIN_PLACE, 1.6f, 0.8f).play(location);
        hook.getThrowable().getItem().remove();
    }

    /** Pulls the brute toward {@code target}, harder the further away it is. */
    void pull(Player player, Location target) {
        final Vector toward = target.toVector().subtract(player.getLocation().toVector());
        final double distance = toward.length();
        if (distance < 0.0001) {
            return;
        }
        final double strength = pullStrength(distance);
        effects.addEffect(player, player, EffectTypes.NO_FALL, skill.getName(), 9999, 1000, true, true,
                Footing::isGrounded);
        VelocityData velocityData = new VelocityData(toward.normalize(), strength, false, 0, 0.4, 1.2, true);
        UtilVelocity.velocity(player, player, velocityData);
        new SoundEffect(Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.4f, 0.8f).play(player.getLocation());
    }

    /**
     * @return the pull for a grapple of {@code distance} blocks
     */
    static double pullStrength(double distance) {
        return Math.min(MAX_PULL, 0.6 + distance * 0.12);
    }
}
