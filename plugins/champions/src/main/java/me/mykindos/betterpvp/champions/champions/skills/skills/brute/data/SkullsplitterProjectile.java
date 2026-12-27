package me.mykindos.betterpvp.champions.champions.skills.skills.brute.data;

import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.EntityCanHurtEntityEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.projectile.Projectile;
import org.bukkit.Effect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * Skullsplitter's thrown axe. It flies until it hits a block or an enemy, then pulls its thrower after it. An enemy it
 * hits bleeds and takes damage. On the shared projectile path (CLANS-218) it carries its use's
 * {@link ProjectileModifiers}: the axes of a use share their hits and only the first to land pulls the thrower, a
 * piercing axe bleeds each enemy it passes through before the last, and a chain jumps on from each enemy it hits.
 */
@Getter
public class SkullsplitterProjectile extends Projectile implements SkillProjectile {

    private final ItemDisplay display;
    private final ItemStack itemStack;
    private final double bleedSeconds;
    private final Skill skill;
    private final float yaw;
    private final double pullStrength;
    private final EffectManager effectManager;
    private final DamageEventProcessor damageEventProcessor;
    private final double damage;
    private final ProjectileModifiers modifiers;
    private final Set<UUID> hits;
    private int pierced;
    /** Set once one axe of the use has pulled the thrower, shared by the use's axes. */
    @Setter
    private AtomicBoolean pulled = new AtomicBoolean();

    public SkullsplitterProjectile(Player caster, double hitboxSize, Location location, long aliveTime, ItemStack axe,
                                   double bleedSeconds, double damage, double pullStrength, Skill skill,
                                   EffectManager effectManager, DamageEventProcessor damageEventProcessor,
                                   ProjectileModifiers modifiers) {
        super(caster, hitboxSize, location, aliveTime);
        this.bleedSeconds = bleedSeconds;
        this.damage = damage;
        this.modifiers = modifiers;
        this.hits = modifiers.hitSet();
        this.skill = skill;
        this.yaw = caster.getLocation().getYaw();
        this.itemStack = axe.clone();
        this.pullStrength = pullStrength;
        this.effectManager = effectManager;
        this.gravity = Projectile.DEFAULT_GRAVITY;
        this.dragCoefficient = 1.0;

        this.display = location.getWorld().spawn(location, ItemDisplay.class, spawned -> {
            spawned.setItemStack(axe);
            spawned.setGlowing(false);
            spawned.setBrightness(new Display.Brightness(15, 15));
            spawned.setPersistent(false);

            Transformation transformation = spawned.getTransformation();
            transformation.getScale().set(1.9, 1.9, 1.9);
            transformation.getLeftRotation().rotateLocalY((float) Math.toRadians(-yaw - 90));
            spawned.setTransformation(transformation);
            spawned.setInterpolationDuration(1);
            spawned.setTeleportDuration(1);
        });
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public boolean isExpired() {
        // allow for the same amount of time to pass after impacting so a player can follow the path
        return isImpacted() ? UtilTime.elapsed(impactTime, aliveTime) : super.isExpired();
    }

    public void remove() {
        if (display != null && display.isValid()) {
            display.remove();
        }
    }

    @Override
    public boolean isFinished() {
        return isMarkForRemoval() || isExpired() || caster.getGameMode() == GameMode.SPECTATOR;
    }

    @Override
    public void finish() {
        remove();
    }

    @Override
    public void discard() {
        remove();
    }

    /**
     * An enemy in the way: one another axe of the use already hit is passed through; one the axe can still pierce is
     * struck and passed through; otherwise the axe lands on it.
     */
    @Override
    protected CollisionResult onCollide(RayTraceResult result) {
        if (!(result.getHitEntity() instanceof LivingEntity target)) {
            return CollisionResult.IMPACT;
        }
        if (hits.contains(target.getUniqueId())) {
            return CollisionResult.CONTINUE;
        }
        if (pierced < modifiers.pierces()) {
            hits.add(target.getUniqueId());
            strike(target, modifiers.hitDamage(damage, pierced++));
            return CollisionResult.CONTINUE;
        }
        return CollisionResult.IMPACT;
    }

    @Override
    protected void onTick() {
        display.teleport(location.clone().setDirection(display.getLocation().getDirection()));

        // rotation
        if (!isImpacted()) {
            location.getWorld().playSound(location, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.4F, 0.3F);
            Particle.CRIT.builder()
                    .count(3)
                    .speed(0)
                    .offset(0.1, 0.1, 0.1)
                    .location(location)
                    .receivers(60)
                    .spawn();

            final float elapsedTotal = System.currentTimeMillis() - creationTime;
            float pitch = (float) ((elapsedTotal / 1000) / 10f * (-360.0 * 5));
            Vector3f axis = new Vector3f(0, 0, 1);
            AxisAngle4f pitchRotation = new AxisAngle4f((float) Math.toRadians(pitch), axis);
            Transformation transformation = display.getTransformation();
            transformation.getLeftRotation().set(pitchRotation);
            transformation.getLeftRotation().rotateLocalY((float) Math.toRadians(90));
            display.setTransformation(transformation);
        } else if (caster.isValid()) {
            // grace period of 300 millis to allow the player to left up the ground
            if (UtilTime.elapsed(impactTime, 300L) && Footing.isGrounded(caster)) {
                setMarkForRemoval(true);
                Particle.SMOKE.builder()
                        .count(40)
                        .offset(0.5, 0.5, 0.5)
                        .speed(0)
                        .location(location)
                        .receivers(60)
                        .spawn();

                // cues
                Particle.CLOUD.builder()
                        .count(20)
                        .speed(0.1)
                        .offset(0.4, 0.4, 0.4)
                        .location(caster.getLocation())
                        .receivers(60)
                        .spawn();
                location.getWorld().playSound(caster.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1F, 0.3F);
                location.getWorld().playSound(location, Sound.BLOCK_LAVA_POP, 1.2F, 0.3F);
                final Block block = caster.getLocation().getBlock().getRelative(0, -1, 0);
                location.getWorld().playEffect(block.getLocation(), Effect.DESTROY_BLOCK, block.getBlockData());
            }
        }
    }

    @Override
    protected void onImpact(Location location, RayTraceResult result) {
        final Entity hitEntity = result.getHitEntity();

        // boost player, once per use
        final boolean direct = hitEntity instanceof LivingEntity;
        if (pulled.compareAndSet(false, true)) {
            pullCaster(location, hitEntity, direct);
        }

        // cues & bleed
        if (!(hitEntity instanceof LivingEntity damagee)) {
            stick(location, result);
            return;
        }

        remove(); // remove the axe if it hit a player
        hits.add(damagee.getUniqueId());
        damagee.getWorld().playSound(damagee.getLocation(), Sound.ITEM_MACE_SMASH_AIR, 2.0F, 0.0F);
        strike(damagee, modifiers.hitDamage(damage, pierced));
    }

    private void pullCaster(Location location, Entity hitEntity, boolean direct) {
        final Location target = direct ? hitEntity.getLocation() : location;
        effectManager.addEffect(caster, caster, EffectTypes.NO_FALL, skill.getName(), 9999, 1000, true, true, Footing::isGrounded);
        final Vector vector = target.clone().subtract(caster.getLocation()).toVector();
        if (direct) {
            vector.multiply(new Vector(1, 0.5, 1));
        }

        final VelocityData data = new VelocityData(vector, pullStrength, 0.5, 1.2, true);
        UtilVelocity.velocity(caster, caster, data);
    }

    private void stick(Location location, RayTraceResult result) {
        // cancel movement of the axe if it hit a block so it looks like its stuck
        redirect(new Vector(0, 0, 0)); // stay in place
        gravity = new Vector(0, 0, 0); // no gravity
        dragCoefficient = 0.0; // no drag
        // end cancel movement

        final Block block = result.getHitBlock();
        if (block != null) {
            location.getWorld().playSound(location, block.getBlockSoundGroup().getBreakSound(), 1.4F, 0.0F);
            location.getWorld().playSound(location, block.getBlockSoundGroup().getBreakSound(), 1.4F, 2.0F);
            Particle.BLOCK.builder()
                    .count(120)
                    .speed(1)
                    .offset(0.8, 0.8, 0.8)
                    .data(block.getBlockData())
                    .location(location)
                    .receivers(60)
                    .spawn();
        }
    }

    /** Bleeds and damages an enemy the axe hit, then jumps on from them if the use chains. */
    private void strike(LivingEntity damagee, double hitDamage) {
        if (bleed(damagee, hitDamage) && modifiers.chains() > 0) {
            ProjectileChain.jump(caster, damagee, hitDamage, modifiers, hits, this::bleed);
        }
    }

    private boolean bleed(LivingEntity damagee, double hitDamage) {
        final EntityCanHurtEntityEvent event = UtilServer.callEvent(new EntityCanHurtEntityEvent(caster, damagee));
        if (event.getResult() == Event.Result.DENY) {
            return false;
        }
        this.effectManager.addEffect(damagee, caster, EffectTypes.BLEED, 1, (long) (bleedSeconds * 1000));
        damageEventProcessor.processDamageEvent(new DamageEvent(damagee,
                caster,
                null,
                new SkillDamageCause(skill).withBukkitCause(PROJECTILE),
                hitDamage,
                skill.getName()));
        UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target", Translations.keyOrText(damagee.getName()).color(NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
        UtilMessage.message(damagee, skill.getClassType().getDisplayName(), "champions.skill.hit-by", Component.text(caster.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
        return true;
    }
}
