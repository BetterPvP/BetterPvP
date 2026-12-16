package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.data;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.projectile.Projectile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.MAGIC;
import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * Blood Sphere's orb: it drifts forward, slowing down while it drains the enemies around it, then returns to its
 * caster and heals them for part of what it drained. {@code SkillProjectiles} keeps it moving.
 * <p>
 * It carries the use's {@link ProjectileModifiers} (CLANS-218): its damage is multiplied by theirs, it already passes
 * through everything (an area drain), the orbs of one Multishot use share their targets so an enemy is drained by one
 * of them, and with Chain the first drain of each enemy jumps on to the enemies near it.
 */
public final class BloodSphereProjectile extends Projectile implements SkillProjectile {

    private static final String NAME = "Blood Sphere";
    private static final long APPLY_INTERVAL = 400L;

    private final Map<UUID, Long> lastApply = new WeakHashMap<>();
    private final List<Location> damageParticles = new ArrayList<>();
    private final double maxDamage;
    private final double damagePerApply;
    private final double applyRadius;
    private final double impactHealthMultiplier;
    private final double passiveSpeed;
    private final double applySpeed;
    private final double healthSeconds;
    private final double mobHealthModifier;
    private final Skill skill;

    private final ChargeData charge;
    private double damageDealt;
    private final DamageEventProcessor damageEventProcessor;
    private final Champions champions;
    private final ProjectileModifiers modifiers;
    /** The targets the use has claimed, shared by all its orbs under Multishot. */
    private final Set<UUID> claimed;
    /** The targets this orb drains. */
    private final Set<UUID> mine = new HashSet<>();
    /** The most the orb travels at while it is steered (Crimson Tide), in blocks per second. */
    private double steerSpeed = Double.POSITIVE_INFINITY;
    /** Whether the orb was steered since its last tick; it travels at Blood Sphere's speeds once it no longer is. */
    private boolean steered;

    public BloodSphereProjectile(@NotNull Player caster, double hitboxSize, Location location, long expireTime,
                                 float growthPerSecond, double maxDamage, double damagePerSecond, double applyRadius,
                                 double impactHealthMultiplier, double passiveSpeed, double applySpeed,
                                 double healthSeconds, double mobHealthModifier, Skill skill,
                                 DamageEventProcessor damageEventProcessor, Champions champions) {
        this(caster, hitboxSize, location, expireTime, growthPerSecond, maxDamage, damagePerSecond, applyRadius,
                impactHealthMultiplier, passiveSpeed, applySpeed, healthSeconds, mobHealthModifier, skill,
                damageEventProcessor, champions, ProjectileModifiers.SINGLE);
    }

    public BloodSphereProjectile(@NotNull Player caster, double hitboxSize, Location location, long expireTime,
                                 float growthPerSecond, double maxDamage, double damagePerSecond, double applyRadius,
                                 double impactHealthMultiplier, double passiveSpeed, double applySpeed,
                                 double healthSeconds, double mobHealthModifier, Skill skill,
                                 DamageEventProcessor damageEventProcessor, Champions champions,
                                 ProjectileModifiers modifiers) {
        super(caster, hitboxSize, location, expireTime);
        this.modifiers = modifiers;
        this.claimed = modifiers.hitSet();
        this.damagePerApply = (APPLY_INTERVAL / 1000d) * modifiers.damage(damagePerSecond);
        this.maxDamage = maxDamage;
        this.applyRadius = applyRadius;
        this.impactHealthMultiplier = impactHealthMultiplier;
        this.passiveSpeed = passiveSpeed;
        this.applySpeed = applySpeed;
        this.healthSeconds = healthSeconds;
        this.mobHealthModifier = mobHealthModifier;

        this.charge = new ChargeData(growthPerSecond);
        this.skill = skill;
        charge.setSoundInterval(APPLY_INTERVAL);
        this.damageEventProcessor = damageEventProcessor;
        this.champions = champions;
    }

    @Override
    protected void onTick() {
        // Play travel particles
        final Collection<Player> nearby = this.location.getNearbyPlayers(60);
        for (Location point : interpolateLine(0.2)) {
            playParticle(point, nearby);
        }

        // If it's impacted, chase the caster
        if (impacted) {
            applyEffects(nearby);
            doImpact();
            return;
        }

        // Change speed d on if we are applying or not
        final List<KeyValue<LivingEntity, EntityProperty>> toApply = UtilEntity.getNearbyEntities(Objects.requireNonNull(this.caster),
                this.location,
                this.applyRadius,
                EntityProperty.ALL);
        toApply.removeIf(kv -> !canApply(kv.getKey()));

        final Vector currentDirection = this.velocity.clone().normalize();
        final double speed = toApply.isEmpty() ? this.passiveSpeed : this.applySpeed;
        this.redirect(currentDirection.multiply(steered ? Math.min(speed, steerSpeed) : speed));
        steered = false;

        // Sound effects while damaging/healing
        charge.tick();
        if (!toApply.isEmpty()) {
            charge.tickSound(new SoundEffect(Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 2f, 0.2f), this.caster, true);
        }

        new SoundEffect(Sound.BLOCK_WET_GRASS_STEP, 0f, 0.5f).play(location);
        searchNearby(toApply);
        applyEffects(nearby);
    }

    private boolean canApply(@NotNull LivingEntity entity) {
        final Location location = entity.getLocation().add(0, entity.getHeight() / 2d, 0);
        final RayTraceResult result = this.location.getWorld().rayTraceBlocks(this.location,
                location.clone().subtract(this.location).toVector().normalize(),
                this.location.distance(location),
                FluidCollisionMode.NEVER,
                true);

        return result == null || result.getHitBlock() == null;
    }

    private void playParticle(Location point, Collection<Player> nearby) {
        final Color color = Math.random() > 0.5 ? Color.fromRGB(122, 6, 16) : Color.fromRGB(150, 6, 18);
        Particle.DUST_COLOR_TRANSITION.builder()
                .location(point)
                .data(new Particle.DustTransition(color, Color.BLACK, 0.5f + 5.0f * this.charge.getCharge()))
                .receivers(nearby)
                .spawn();
    }

    private void doImpact() {
        if (caster == null || !caster.isOnline()) {
            return;
        }

        if (caster.getWorld() != location.getWorld()) {
            markForRemoval = true;
            return;
        }

        // Make it chase the caster constantly
        final Location centerBody = caster.getLocation().add(0, caster.getHeight() / 2d, 0);
        final Vector direction = centerBody.clone().subtract(location).toVector();
        redirect(direction.normalize().multiply(passiveSpeed));

        if (location.distanceSquared(centerBody) < 0.3) {
            deliver();
        }
    }

    /**
     * The orb reaches its caster: they gain their share of what it drained, and it is gone.
     */
    private void deliver() {
        Particle.SCULK_SOUL.builder()
                .location(location)
                .count(10)
                .speed(0)
                .offset(1, 1, 1)
                .receivers(location.getNearbyPlayers(60))
                .spawn();

        new SoundEffect(Sound.BLOCK_CONDUIT_ACTIVATE, 2f, 1f).play(location);

        final double gained = this.damageDealt * this.impactHealthMultiplier;
        UtilPlayer.slowHealth(champions, caster, gained, (int) (healthSeconds * 20), true);
        UtilMessage.message(caster, NAME, "champions.skill.gained-health", Component.text(UtilFormat.formatNumber(gained), NamedTextColor.YELLOW));
        this.markForRemoval = true;
    }

    private void searchNearby(List<KeyValue<LivingEntity, EntityProperty>> toApply) {
        // Damage nearby enemies and queue healing for friendly entities
        final Iterator<KeyValue<LivingEntity, EntityProperty>> iterator = toApply.iterator();
        while (iterator.hasNext()) {
            final KeyValue<LivingEntity, EntityProperty> next = iterator.next();
            final LivingEntity entity = next.getKey();

            // Don't apply if we've already applied recently
            if (UtilTime.elapsed(lastApply.getOrDefault(entity.getUniqueId(), 0L), APPLY_INTERVAL)) {
                lastApply.put(entity.getUniqueId(), System.currentTimeMillis());
            } else {
                continue;
            }

            if (next.getValue() != EntityProperty.FRIENDLY) { // Damage
                final boolean first = !mine.contains(entity.getUniqueId());
                if (first && !claimed.add(entity.getUniqueId())) {
                    iterator.remove();
                    continue; // another orb of the same use drains this one
                }
                mine.add(entity.getUniqueId());

                final double realDamage = Math.min(maxDamage - damageDealt, this.damagePerApply * this.charge.getCharge());
                if (realDamage <= 0) {
                    continue;
                }

                double toDamage = realDamage;
                if (!(entity instanceof Player)) {
                    toDamage *= this.mobHealthModifier;
                }

                final DamageEvent event = new DamageEvent(entity,
                        this.caster,
                        null,
                        new SkillDamageCause(skill).withCategory(MAGIC).withBukkitCause(PROJECTILE),
                        toDamage,
                        NAME);

                event.getDurabilityParameters().disableAttackerDurability();
                damageEventProcessor.processDamageEvent(event);

                if (!event.isCancelled()) {
                    damageParticles.add(entity.getLocation().add(0, entity.getHeight() / 2d, 0));
                    damageDealt += realDamage;
                    if (first && modifiers.chains() > 0) {
                        ProjectileChain.jump(Objects.requireNonNull(caster), entity, realDamage, modifiers, claimed, this::chainDrain);
                    }
                }
            }

            iterator.remove();
        }
    }

    private void applyEffects(Collection<Player> nearby) {
        // Damage particles chase back to the sphere
        final Iterator<Location> damageIterator = damageParticles.iterator();
        while (damageIterator.hasNext()) {
            final Location point = damageIterator.next();
            final Location direction = this.location.clone().subtract(point);
            direction.multiply(applySpeed * 0.8f);
            Particle.DUST.builder()
                    .data(new Particle.DustOptions(Color.MAROON, 0.7f))
                    .location(point.add(direction))
                    .count(1)
                    .speed(0)
                    .receivers(nearby)
                    .spawn();

            if (point.distanceSquared(this.location) < 0.3) {
                damageIterator.remove();
            }
        }
    }

    /** A Chain jump: drain the enemy it reached once, counting toward what the orb gives back. */
    private void chainDrain(@NotNull LivingEntity target, double damage) {
        final double realDamage = Math.min(maxDamage - damageDealt, damage);
        if (realDamage <= 0) {
            return;
        }
        final DamageEvent event = new DamageEvent(target,
                this.caster,
                null,
                new SkillDamageCause(skill).withCategory(MAGIC).withBukkitCause(PROJECTILE),
                target instanceof Player ? realDamage : realDamage * this.mobHealthModifier,
                NAME);
        event.getDurabilityParameters().disableAttackerDurability();
        damageEventProcessor.processDamageEvent(event);
        if (!event.isCancelled()) {
            damageParticles.add(target.getLocation().add(0, target.getHeight() / 2d, 0));
            damageDealt += realDamage;
        }
    }

    /**
     * Turn the orb toward {@code direction} (Crimson Tide's steering), by at most {@code maxTurn} radians, so it
     * swings round smoothly instead of snapping. Until it is no longer steered it travels at no more than
     * {@code speed} blocks per second; Blood Sphere's slower drain speed still applies.
     *
     * @param direction where the orb should head
     * @param speed     the most it travels at while steered, in blocks per second
     * @param maxTurn   the most it turns by in one call, in radians
     */
    public void steer(@NotNull Vector direction, double speed, double maxTurn) {
        if (impacted || direction.lengthSquared() == 0) {
            return;
        }
        final Vector target = direction.clone().normalize();
        final Vector heading = this.velocity.lengthSquared() > 0 ? this.velocity.clone().normalize() : target.clone();
        this.steerSpeed = speed;
        this.steered = true;
        final double current = this.velocity.length();
        redirect(turn(heading, target, maxTurn).multiply(Math.min(current > 0 ? current : passiveSpeed, speed)));
    }

    /**
     * @return {@code heading} turned toward {@code target} by at most {@code maxTurn} radians, both unit vectors
     */
    static @NotNull Vector turn(@NotNull Vector heading, @NotNull Vector target, double maxTurn) {
        final double angle = heading.angle(target);
        if (!(angle > maxTurn)) {
            return target.clone();
        }
        Vector axis = heading.getCrossProduct(target);
        if (axis.lengthSquared() < 1.0E-9) { // straight behind: turn sideways
            axis = heading.getCrossProduct(Math.abs(heading.getY()) < 0.99 ? new Vector(0, 1, 0) : new Vector(1, 0, 0));
        }
        return heading.clone().rotateAroundNonUnitAxis(axis, maxTurn).normalize();
    }

    /**
     * Bring the orb back at once (Crimson Tide's recall): the caster gains their share now, instead of after the
     * orb's flight back.
     */
    public void returnNow() {
        if (markForRemoval || caster == null || !caster.isOnline()) {
            return;
        }
        if (!impacted) {
            impact();
        }
        location = caster.getLocation().add(0, caster.getHeight() / 2d, 0);
        deliver();
    }

    /**
     * @return the damage the orb has drained so far
     */
    public double getDamageDealt() {
        return damageDealt;
    }

    @Override
    public boolean isFinished() {
        return isExpired() || isMarkForRemoval();
    }

    @Override
    public void finish() {
        markForRemoval = true;
    }

    @Override
    public void discard() {
        markForRemoval = true;
    }

    @Override
    protected CollisionResult onCollide(RayTraceResult result) {
        return CollisionResult.REFLECT_BLOCKS;
    }

    @Override
    protected void onImpact(Location location, RayTraceResult result) {
        // Remove if expired
        if (isExpired()) {
            markForRemoval = true;
            return;
        }

        new SoundEffect(Sound.BLOCK_CONDUIT_ACTIVATE, 2f, 1f).play(location);
        Particle.LARGE_SMOKE.builder()
                .location(location)
                .count(20)
                .speed(0)
                .offset(1, 1, 1)
                .receivers(location.getNearbyPlayers(60))
                .spawn();
    }
}