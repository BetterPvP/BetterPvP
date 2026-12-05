package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;

/**
 * Meteor (CLANS-220), the skill-specific override of Fire Blast: instead of throwing a fireball, the mage calls one
 * down onto the block they look at, up to {@code range} blocks away (or the ground under the point at that range).
 * It falls for {@code delay} seconds, marked by a ring of flame where it will land, then explodes there with Fire
 * Blast's own explosion.
 * <p>
 * The explosion's radius ×{@code radius-multiplier} and damage +{@code damage-increase} are stat changes of the
 * override ({@code MageOverrides}), read through the stat lookup for the player it applies to, so the skill's
 * description shows them too. Cooldown, gates and costs are Fire Blast's.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Fire Blast is Fire Blast.
 */
public class MeteorInteraction extends SkillInteraction<FireBlast> {

    /** How high above its target the meteor starts falling. */
    static final double FALL_HEIGHT = 20.0;

    private final FireBlastInteraction fireBlast;
    private final Champions champions;
    @Getter
    private final double range;
    @Getter
    private final double delay;

    @AssistedInject
    public MeteorInteraction(@Assisted @NotNull FireBlastInteraction fireBlast, @NotNull SkillLevelService levels,
                             @NotNull SkillCosts costs, @NotNull Champions champions, @Assisted("range") double range,
                             @Assisted("delay") double delay) {
        super(fireBlast.getSkill(), InteractionInputs.RIGHT_CLICK, levels, costs);
        this.fireBlast = fireBlast;
        this.champions = champions;
        this.range = range;
        this.delay = delay;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull MeteorInteraction create(@NotNull FireBlastInteraction fireBlast, @Assisted("range") double range,
                                          @Assisted("delay") double delay);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final Location target = target(player, range);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.0f, 0.6f);
        final long ticks = Math.max(1L, Math.round(delay * 20));
        new BukkitRunnable() {
            long tick = 0;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }
                if (tick >= ticks) {
                    cancel();
                    land(player, level, target);
                    return;
                }
                falling(target, 1.0 - (double) tick / ticks);
                tick++;
            }
        }.runTaskTimer(champions, 0, 1);
        return InteractionResult.Success.ADVANCE;
    }

    /** The meteor lands: Fire Blast's explosion where it was called, a block above the ground as a fireball's is. */
    void land(@NotNull Player player, int level, @NotNull Location target) {
        target.getWorld().playSound(target, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 2.0f, 0.8f);
        fireBlast.explode(player, target.clone().add(0, 1, 0), level, ProjectileModifiers.SINGLE, new HashSet<>());
    }

    /** The ring of flame where it will land, and the meteor itself, {@code height} of the way up its fall. */
    private void falling(Location target, double height) {
        for (int degree = 0; degree < 360; degree += 20) {
            final double x = 1.5 * Math.cos(Math.toRadians(degree));
            final double z = 1.5 * Math.sin(Math.toRadians(degree));
            Particle.FLAME.builder().location(target.clone().add(x, 0.2, z)).count(1).speed(0).receivers(60).spawn();
        }
        final Location meteor = target.clone().add(0, 1 + FALL_HEIGHT * height, 0);
        Particle.LAVA.builder().location(meteor).count(3).offset(0.3, 0.3, 0.3).receivers(60).spawn();
        Particle.LARGE_SMOKE.builder().location(meteor).count(2).offset(0.2, 0.2, 0.2).speed(0).receivers(60).spawn();
    }

    /**
     * @return the top of the block the player looks at within {@code range}; failing that, the ground under the point
     * {@code range} blocks ahead (or that point itself, if there is no ground below it)
     */
    static @NotNull Location target(@NotNull Player player, double range) {
        final Block looked = player.getTargetBlockExact((int) Math.ceil(range));
        if (looked != null && player.getEyeLocation().distance(looked.getLocation().add(0.5, 0.5, 0.5)) <= range + 1) {
            return looked.getLocation().add(0.5, 1, 0.5);
        }
        final Vector ahead = player.getEyeLocation().getDirection().multiply(range);
        final Location point = player.getEyeLocation().add(ahead);
        final Location ground = point.clone();
        for (int down = 0; down < range && ground.getY() > ground.getWorld().getMinHeight(); down++) {
            final Block below = ground.clone().subtract(0, 1, 0).getBlock();
            if (BlockKinds.solid(below)) {
                return below.getLocation().add(0.5, 1, 0.5);
            }
            ground.subtract(0, 1, 0);
        }
        return point;
    }
}
