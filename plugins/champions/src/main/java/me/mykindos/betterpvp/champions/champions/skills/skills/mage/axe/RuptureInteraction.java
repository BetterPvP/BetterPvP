package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/**
 * Rupture, on right click with an axe: earth erupts in a line ahead of the mage for two seconds, knocking up, slowing
 * and hurting each enemy it reaches once.
 * <p>
 * The listener skill's {@code activate}, with two maps gone: the enemies one cast has hit are the cast's own set
 * rather than a per-player map, and each block display removes itself after four seconds rather than waiting in a
 * map for an updater. The damage and slow duration go through the stat lookup.
 */
@Singleton
public class RuptureInteraction extends SkillInteraction<Rupture> {

    /** How long the eruption runs, in ticks. */
    private static final long RUNS_FOR = 40L;
    /** How long each piece of erupted earth stays, in ticks. */
    private static final long DISPLAY_TICKS = 80L;

    private final Champions champions;
    private final EffectManager effects;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    RuptureInteraction(Rupture skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                       EffectManager effects, DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.effects = effects;
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        // calculate it from player yaw
        final double yaw = Math.toRadians(player.getLocation().getYaw() + 90.0F);
        final Vector vector = new Vector(Math.cos(yaw), 0, Math.sin(yaw)).normalize().multiply(0.6D);
        final Location loc = player.getLocation().subtract(0.0D, 1.0D, 0.0D).add(vector);
        loc.setY(Math.floor(loc.getY()));

        final double damage = skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level));
        final long slow = (long) (skill.stat(player, SkillStat.DURATION, skill.getSlowDuration(level)) * 1000L);
        final Set<LivingEntity> hit = new HashSet<>();
        final BukkitTask eruption = new BukkitRunnable() {
            @Override
            public void run() {
                if (!step(player, loc, vector, hit, damage, slow)) {
                    cancel();
                }
            }
        }.runTaskTimer(champions, 0, 2);
        UtilServer.runTaskLater(champions, eruption::cancel, RUNS_FOR);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * Moves the eruption on by one step.
     *
     * @return false once it has run into something and stops
     */
    private boolean step(Player player, Location loc, Vector vector, Set<LivingEntity> hit, double damage, long slow) {
        if ((!BlockKinds.airFoliage(loc.getBlock())) && BlockKinds.solid(loc.getBlock())) {
            loc.add(0.0D, 1.0D, 0.0D);
        }
        if ((!BlockKinds.airFoliage(loc.getBlock())) && BlockKinds.solid(loc.getBlock())) {
            return false;
        }
        if (loc.getBlock().getType().name().contains("DOOR")) {
            return false;
        }
        if ((loc.clone().add(0.0D, -1.0D, 0.0D).getBlock().getType() == Material.AIR)) {
            Block halfBlock = loc.clone().add(0, -0.5, 0).getBlock();
            if (!halfBlock.getType().name().contains("SLAB") && !halfBlock.getType().name().contains("STAIR")) {
                loc.add(0.0D, -1.0D, 0.0D);
            }
        }

        loc.add(vector);
        for (int i = 0; i < 3; i++) {
            final Location tempLoc = new Location(player.getWorld(), loc.getX() + UtilMath.randDouble(-1.5D, 1.5D),
                    loc.getY() + UtilMath.randDouble(0.3D, 0.8D) - 0.75, loc.getZ() + UtilMath.randDouble(-1.5D, 1.5D));
            final Block nearestSolidBlock = nearestSolidBlock(loc);
            if (nearestSolidBlock == null) {
                return false;
            }

            final BlockDisplay display = loc.getWorld().spawn(tempLoc.clone().add(0, 1.0, 0), BlockDisplay.class, spawned -> {
                spawned.setBlock(nearestSolidBlock.getBlockData());
                spawned.setPersistent(false);
                float angle = (float) Math.toRadians(UtilMath.randomInt(25));
                spawned.setTransformation(new Transformation(
                        new Vector3f(-0.5f, -0.2f - 1, -0.5f),
                        new AxisAngle4f(angle, (float) Math.random(), (float) Math.random(), (float) Math.random()),
                        new Vector3f(0.6f, 0.6f, 0.6f),
                        new AxisAngle4f()
                ));
            });
            UtilServer.runTaskLater(champions, display::remove, DISPLAY_TICKS);

            new SoundEffect(nearestSolidBlock.getBlockSoundGroup().getBreakSound(), 0.8f, 1).play(display.getLocation());
            Particle.BLOCK.builder()
                    .count(30)
                    .offset(0.5, 0.5, 0.5)
                    .location(tempLoc)
                    .data(nearestSolidBlock.getBlockData())
                    .receivers(60)
                    .spawn();

            for (LivingEntity ent : UtilEntity.getNearbyEnemies(player, display.getLocation(), 1)) {
                if (!hit.add(ent)) {
                    continue;
                }
                final VelocityData velocityData = new VelocityData(vector.clone(), 0.6, false, 0.0, 0.8, 2.0, false);
                UtilVelocity.velocity(ent, player, velocityData, VelocityType.CUSTOM);
                effects.addEffect(ent, player, EffectTypes.SLOWNESS, skill.getSlowStrength(), slow);
                damageEventProcessor.processDamageEvent(new DamageEvent(ent, player, null,
                        new SkillDamageCause(skill), damage, skill.getName()));
            }
        }
        return true;
    }

    private static @Nullable Block nearestSolidBlock(Location location) {
        for (int y = 0; y < location.getY(); y++) {
            Block block = location.clone().subtract(0, y, 0).getBlock();
            if (!BlockKinds.airFoliage(block) && BlockKinds.solid(block)) {
                return block;
            }
        }
        return null;
    }
}
