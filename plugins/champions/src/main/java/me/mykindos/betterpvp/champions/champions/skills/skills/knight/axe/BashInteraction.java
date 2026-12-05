package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Bash (CLANS-305), the skill-specific override of Shield Smash: the smash is Shield Smash's, and every enemy it knocks
 * into a wall is stunned for {@code stun} seconds, with the game's stun effect.
 * <p>
 * Each enemy knocked away is watched for {@link #WINDOW_TICKS} ticks. They hit a wall when, on a tick, they moved less
 * than {@link #STOPPED} blocks the way they were knocked while a solid block stands right in front of them that way, at
 * their feet or their body. Position is compared rather than velocity because a player's velocity is the client's and
 * the server does not see it.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Shield Smash is Shield Smash.
 */
public class BashInteraction extends WrappingSkillInteraction<ShieldSmash> {

    /** How long after the smash an enemy can still hit a wall: three quarters of a second. */
    static final int WINDOW_TICKS = 15;

    /** Moving less than this far the way they were knocked in one tick counts as stopped. */
    static final double STOPPED = 0.1;

    /** How far past the edge of their hitbox a wall can be and still count as hit. */
    static final double REACH = 0.3;

    private final ShieldSmashInteraction shieldSmash;
    private final Champions champions;
    private final EffectManager effects;
    @Getter
    private final double stun;

    @AssistedInject
    public BashInteraction(@Assisted @NotNull ShieldSmashInteraction shieldSmash, @NotNull Champions champions,
                           @NotNull EffectManager effects, @Assisted double stun) {
        super(shieldSmash);
        this.shieldSmash = shieldSmash;
        this.champions = champions;
        this.effects = effects;
        this.stun = stun;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull BashInteraction create(@NotNull ShieldSmashInteraction shieldSmash, double stun);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final Vector direction = player.getLocation().getDirection().setY(0);
        final List<LivingEntity> knocked = shieldSmash.smash(player, level);
        if (direction.lengthSquared() < 1e-6) {
            return InteractionResult.Success.ADVANCE; // looking straight up or down knocks nobody sideways
        }
        direction.normalize();
        for (LivingEntity target : knocked) {
            final Watch watch = new Watch(player, target, direction);
            new BukkitRunnable() {
                @Override
                public void run() {
                    if (watch.step()) {
                        cancel();
                    }
                }
            }.runTaskTimer(champions, 1L, 1L);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * @return whether a solid block stands right in front of {@code target} the way {@code direction} points, at their
     * feet or their body
     */
    static boolean wallAhead(@NotNull LivingEntity target, @NotNull Vector direction) {
        final double ahead = target.getWidth() / 2 + REACH;
        final Location feet = target.getLocation();
        for (double up : new double[]{0.1, Math.min(1.0, target.getHeight() - 0.1)}) {
            final Location probe = feet.clone().add(direction.getX() * ahead, up, direction.getZ() * ahead);
            if (probe.getBlock().getType().isSolid()) {
                return true;
            }
        }
        return false;
    }

    /** One enemy knocked away, watched for a wall. */
    final class Watch {

        private final Player knight;
        private final LivingEntity target;
        private final Vector direction;
        private Location last;
        private int ticks;

        Watch(@NotNull Player knight, @NotNull LivingEntity target, @NotNull Vector direction) {
            this.knight = knight;
            this.target = target;
            this.direction = direction;
            this.last = target.getLocation();
        }

        /**
         * One tick of the watch: stuns the target if they hit a wall.
         *
         * @return whether the watch is over (they hit a wall, the window passed, or they are gone)
         */
        boolean step() {
            if (++ticks > WINDOW_TICKS || !target.isValid() || target.isDead()
                    || !target.getWorld().equals(last.getWorld())) {
                return true;
            }
            final Location now = target.getLocation();
            final double moved = now.toVector().subtract(last.toVector()).dot(direction);
            last = now;
            if (moved < STOPPED && wallAhead(target, direction)) {
                effects.addEffect(target, knight, EffectTypes.STUN, (long) (stun * 1000L));
                target.getWorld().playSound(now, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 1f, 0.6f);
                return true;
            }
            return false;
        }
    }
}
