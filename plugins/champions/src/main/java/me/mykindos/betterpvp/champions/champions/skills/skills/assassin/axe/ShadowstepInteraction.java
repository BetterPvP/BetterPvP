package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.location.Teleports;
import org.bukkit.Effect;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Shadowstep (CLANS-220), the skill-specific override of Blink: the blink lands behind the enemy you are looking at
 * within Blink's range, facing them. With no enemy in sight it is a normal blink. There is no De-Blink, so a second
 * click is just another use, and Blink's suffocation handler (which forced a De-Blink) is gone too. The +2 s cooldown
 * is the override's own stat change, read through the stat lookup.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Blink is Blink.
 */
public class ShadowstepInteraction extends SkillInteraction<Blink> {

    /** How far behind the target the caster lands, in blocks. */
    static final double BEHIND = 1.2;

    private final TeleportRules teleportRules;

    @AssistedInject
    public ShadowstepInteraction(@Assisted @NotNull Blink skill, @NotNull SkillLevelService levels,
                                 @NotNull SkillCosts costs, @NotNull TeleportRules teleportRules) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.teleportRules = teleportRules;
    }

    /** Builds it from what it rewrites. */
    @AssistedFactory
    public interface Factory {
        @NotNull ShadowstepInteraction create(@NotNull Blink skill);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final double range = skill.stat(player, SkillStat.RANGE, skill.getMaxTravelDistance(level));
        final Location origin = player.getLocation();
        final LivingEntity target = target(player, range);
        final Location behind = target == null ? null : behind(target.getLocation(), BEHIND);
        if (behind != null && isClear(behind)) {
            player.leaveVehicle();
            player.teleportAsync(behind).thenAccept(success -> {
                if (Boolean.TRUE.equals(success)) {
                    player.setFallDistance(0);
                    landed(player, origin);
                }
            });
            return InteractionResult.Success.ADVANCE;
        }

        Teleports.teleportForward(teleportRules, player, range, false, success -> {
            if (Boolean.TRUE.equals(success)) {
                landed(player, origin);
            }
        });
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * @return the enemy the player looks at within {@code range}, with no block in the way, or null
     */
    static @Nullable LivingEntity target(@NotNull Player player, double range) {
        final Location eye = player.getEyeLocation();
        final RayTraceResult result = player.getWorld().rayTrace(eye, eye.getDirection(), range,
                FluidCollisionMode.NEVER, true, 0.5, entity -> UtilEntity.IS_ENEMY.test(player, entity));
        return result != null && result.getHitEntity() instanceof LivingEntity hit ? hit : null;
    }

    /**
     * @param target   where the target stands, facing the way they look
     * @param distance how far behind them
     * @return the spot {@code distance} blocks behind the target on the level, facing them
     */
    static @NotNull Location behind(@NotNull Location target, double distance) {
        final Vector facing = target.getDirection().setY(0);
        if (facing.lengthSquared() < 1.0E-6) {
            facing.setX(0).setZ(1);
        }
        facing.normalize();
        final Location spot = target.clone().subtract(facing.clone().multiply(distance));
        spot.setDirection(facing);
        spot.setPitch(0);
        return spot;
    }

    private static boolean isClear(@NotNull Location feet) {
        final Block block = feet.getBlock();
        return block.isPassable() && block.getRelative(0, 1, 0).isPassable();
    }

    private static void landed(@NotNull Player player, @NotNull Location origin) {
        final Location from = origin.clone().add(0, player.getHeight() / 2, 0);
        final Location to = player.getLocation().add(0, player.getHeight() / 2, 0);
        final double distance = from.distance(to);
        if (distance > 0) {
            final Vector step = to.toVector().subtract(from.toVector()).normalize().multiply(0.15);
            final Location point = from.clone();
            for (double travelled = 0; travelled < distance; travelled += 0.15) {
                player.getWorld().spawnParticle(Particle.SQUID_INK, point, 0, 0, 0, 0, 0);
                point.add(step);
            }
        }
        player.getWorld().playEffect(origin, Effect.BLAZE_SHOOT, 0);
        player.getWorld().playEffect(player.getLocation(), Effect.BLAZE_SHOOT, 0);
    }
}
