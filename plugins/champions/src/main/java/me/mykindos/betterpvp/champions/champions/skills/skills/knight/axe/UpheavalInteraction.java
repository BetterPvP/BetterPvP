package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.location.Surfaces;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Upheaval, on right click with an axe: a line of erupting rock runs out along the ground, pulling each enemy it
 * reaches back toward the knight and damaging them. The listener skill's {@code activate}, unchanged; a look straight
 * up or down still refuses the use after its cooldown has started, as before.
 */
@Singleton
public class UpheavalInteraction extends SkillInteraction<Upheaval> {

    private final Champions champions;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    UpheavalInteraction(Upheaval skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                        DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final Vector direction = player.getLocation().getDirection().setY(0);
        if (direction.lengthSquared() < 0.0001) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        direction.normalize();
        final Vector lateral = new Vector(-direction.getZ(), 0, direction.getX());

        final Location origin = player.getLocation();
        final double maxDistance = skill.getDistance(level);
        final Set<UUID> caught = new HashSet<>();

        new SoundEffect("minecraft", "item.mace.smash_ground_heavy", 0.8f).play(origin);

        new BukkitRunnable() {

            private double travelled = skill.getStepDistance();

            @Override
            public void run() {
                for (int tickStep = 0; tickStep < skill.getStepsPerTick(); tickStep++) {
                    if (travelled > maxDistance || !player.isOnline()) {
                        cancel();
                        return;
                    }

                    final Location step = origin.clone().add(direction.clone().multiply(travelled));
                    final Optional<Location> ground = surfaceAt(step, origin.getY());
                    if (ground.isEmpty()) {
                        cancel();
                        return;
                    }

                    final double progress = travelled / maxDistance;
                    final double height = skill.getMinRockHeight() + (skill.getMaxRockHeight() - skill.getMinRockHeight()) * Math.pow(progress, skill.getHeightRamp());

                    for (int i = 0; i < skill.getRocksPerStep(); i++) {
                        final Location offset = step.clone().add(lateral.clone().multiply(UtilMath.randDouble(-skill.getSpread(), skill.getSpread())));
                        surfaceAt(offset, origin.getY()).ifPresent(surface -> erupt(surface, height));
                    }

                    if (tickStep == 0) { // One crunch per tick, however much ground it covers
                        final Location impact = ground.get();
                        new SoundEffect(impact.getBlock().getBlockSoundGroup().getBreakSound(), 0.6f, 0.7f).play(impact);
                    }

                    for (LivingEntity enemy : UtilEntity.getNearbyEnemies(player, step, skill.getHitRadius())) {
                        if (!caught.add(enemy.getUniqueId())) {
                            continue;
                        }
                        heave(player, enemy, level);
                    }

                    travelled += skill.getStepDistance();
                }
            }
        }.runTaskTimer(champions, 0L, 1L);

        return InteractionResult.Success.ADVANCE;
    }
    /**
     * Yanks the enemy off their feet and back toward the caster, so the ground smash reads as a summons
     * rather than a shove.
     */
    private void heave(Player player, LivingEntity enemy, int level) {
        Vector pull = player.getLocation().toVector().subtract(enemy.getLocation().toVector()).setY(0);
        if (pull.lengthSquared() < 0.0001) {
            pull = player.getLocation().getDirection().setY(0).multiply(-1);
        }
        pull.normalize();

        final VelocityData velocityData = new VelocityData(pull, skill.getPullStrength(), false, 0.0, 0.45, 0.7, true);
        UtilVelocity.velocity(enemy, player, velocityData, VelocityType.CUSTOM);

        final DamageEvent damageEvent = new DamageEvent(enemy, player, null, new SkillDamageCause(skill), skill.getDamage(level), skill.getName());
        damageEvent.setKnockback(false); // Outward knockback would undo the pull
        damageEventProcessor.processDamageEvent(damageEvent);
    }
    private Optional<Location> surfaceAt(Location location, double originY) {
        final Location probe = location.clone();
        probe.setY(originY + 1);
        final Optional<Location> surface = Surfaces.getClosestSurfaceBelow(probe, 3.0);
        if (surface.isEmpty()) {
            return Optional.empty();
        }

        final Location result = surface.get();
        final double top = Math.floor(result.getY()) + 1;
        if (top - originY > 2.25) {
            return Optional.empty(); // Ran into a wall rather than a step
        }

        result.setY(top);
        return Optional.of(result);
    }
    /**
     * Raises a column of debris whose top sits {@code height} blocks above the surface. A single display is
     * only one block tall, so anything taller is built by stacking cubes downward from that top - the lowest
     * one ends up partially buried, which hides the seam with the ground.
     */
    private void erupt(Location surface, double height) {
        final Block block = surface.clone().subtract(0, 0.5, 0).getBlock();
        final BlockData data = block.getBlockData();
        final double shardHeight = skill.getRockScale() * 1.5;
        final boolean shard = height >= shardHeight;
        final double stacked = shard ? height - shardHeight : height;
        final int cubes = Math.max(shard ? 0 : 1, (int) Math.ceil(stacked / skill.getRockScale()));

        for (int i = 0; i < cubes; i++) {
            final Location centre = surface.clone().add(0, stacked - skill.getRockScale() * (i + 0.5), 0);
            final Vector3f scale = new Vector3f(
                    (float) (skill.getRockScale() * UtilMath.randDouble(0.85, 1.15)),
                    (float) skill.getRockScale(),
                    (float) (skill.getRockScale() * UtilMath.randDouble(0.85, 1.15)));
            spawnRock(centre, data, scale, tumble(35));
        }

        if (shard) {
            final Location tip = surface.clone().add(0, stacked + shardHeight / 2, 0);
            final float width = (float) (skill.getRockScale() * 0.45);
            spawnRock(tip, data, new Vector3f(width, (float) shardHeight, width), tilt());
        }

        Particle.BLOCK.builder()
                .location(surface.clone().add(0, 0.2, 0))
                .data(data)
                .offset(0.3, 0.2, 0.3)
                .count(12)
                .receivers(48)
                .spawn();
    }
    private BlockDisplay spawnRock(Location centre, BlockData data, Vector3f scale, Quaternionf rotation) {
        final BlockDisplay display = centre.getWorld().spawn(centre, BlockDisplay.class, spawned -> {
            spawned.setBlock(data);
            spawned.setPersistent(false);

            // Blocks render from their corner, so the centring offset has to be rotated with them
            final Vector3f translation = rotation.transform(new Vector3f(-scale.x / 2f, -scale.y / 2f, -scale.z / 2f));
            spawned.setTransformation(new Transformation(translation, rotation, scale, new Quaternionf()));
        });

        UtilServer.runTaskLater(champions, () -> sink(display), skill.getLifespanTicks());
        return display;
    }
    private void sink(BlockDisplay display) {
        if (!display.isValid()) {
            return;
        }

        final Transformation transformation = display.getTransformation();
        transformation.getTranslation().add(0f, -2.5f, 0f);
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(skill.getSinkTicks());
        display.setTransformation(transformation);

        UtilServer.runTaskLater(champions, display::remove, skill.getSinkTicks() + 1L);
    }
    private Quaternionf tumble(double maxDegrees) {
        final Vector3f axis = new Vector3f(
                (float) UtilMath.randDouble(-1, 1),
                (float) UtilMath.randDouble(-1, 1),
                (float) UtilMath.randDouble(-1, 1));
        if (axis.lengthSquared() < 0.0001f) {
            axis.set(0f, 1f, 0f);
        }
        return new Quaternionf().fromAxisAngleRad(axis.normalize(), (float) Math.toRadians(UtilMath.randDouble(0, maxDegrees)));
    }
    private Quaternionf tilt() {
        final Vector3f axis = new Vector3f((float) UtilMath.randDouble(-1, 1), 0f, (float) UtilMath.randDouble(-1, 1));
        if (axis.lengthSquared() < 0.0001f) {
            axis.set(1f, 0f, 0f);
        }
        return new Quaternionf().fromAxisAngleRad(axis.normalize(), (float) Math.toRadians(UtilMath.randDouble(8, 26)));
    }
}
