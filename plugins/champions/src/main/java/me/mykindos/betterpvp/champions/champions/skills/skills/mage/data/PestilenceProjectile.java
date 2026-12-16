package me.mykindos.betterpvp.champions.champions.skills.skills.mage.data;

import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.core.combat.events.EntityCanHurtEntityEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.projectile.Projectile;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * One Pestilence cloud in flight: it weakens each enemy it touches and turns towards the nearest enemy in range it
 * hasn't touched, until none is left or it goes too long without one. {@code SkillProjectiles} ticks it.
 */
public class PestilenceProjectile extends Projectile implements SkillProjectile {

    private final Set<UUID> hitEntities;
    private final Consumer<LivingEntity> struck;
    private final EffectManager effectManager;
    private final double radius;
    private final double weaknessDuration;
    private final int weaknessLevel;
    private long lastTargetTime;

    public PestilenceProjectile(@Nullable Player caster, double hitboxSize, Location location, long aliveTime, EffectManager effectManager, double radius, double weaknessDuration, int weaknessLevel, Set<UUID> hits, Consumer<LivingEntity> struck) {
        super(caster, hitboxSize, location, aliveTime);
        this.hitEntities = hits;
        this.struck = struck;
        this.lastTargetTime = getCreationTime();
        this.effectManager = effectManager;
        this.radius = radius;
        this.weaknessDuration = weaknessDuration;
        this.weaknessLevel = weaknessLevel;
    }

    @Override
    public boolean isExpired() {
        return UtilTime.elapsed(lastTargetTime, aliveTime);
    }

    @Override
    protected void onTick() {
        // Play travel particles
        final Collection<Player> receivers = location.getNearbyPlayers(60);
        for (Location point : interpolateLine()) {
            // Play travel particles
            Particle.TRIAL_OMEN.builder()
                    .location(point)
                    .count(1)
                    .speed(0.5)
                    .offset(0.1, 0.1, 0.1)
                    .receivers(receivers)
                    .spawn();
        }

        new SoundEffect(Sound.ENTITY_ARMADILLO_BRUSH, 0f, 1f).play(location);
    }

    @Override
    protected boolean canCollideWith(Entity entity) {
        if (!super.canCollideWith(entity) || hitEntities.contains(entity.getUniqueId())) {
            return false;
        }

        final EntityCanHurtEntityEvent event = new EntityCanHurtEntityEvent(caster, (LivingEntity) entity);
        event.callEvent();
        return event.getResult() != Event.Result.DENY;
    }

    @Override
    protected void onImpact(Location location, RayTraceResult result) {
        // we hit a block as per #onCollide
        Particle.ITEM_SLIME.builder()
                .location(location)
                .count(50)
                .offset(0.5, 0.5, 0.5)
                .speed(0.5)
                .receivers(location.getNearbyPlayers(60))
                .spawn();
        new SoundEffect(Sound.BLOCK_GRASS_PLACE, 0.5f, 1f).play(location);
        new SoundEffect(Sound.BLOCK_GRASS_PLACE, 1.5f, 1f).play(location);
    }

    @Override
    protected CollisionResult onCollide(RayTraceResult result) {
        final Entity hitEntity = result.getHitEntity();
        if (hitEntity == null) {
            this.markForRemoval = true; // we hit a block
            return CollisionResult.IMPACT;
        }

        // Apply weakness
        LivingEntity livingEntity = (LivingEntity) hitEntity;
        hitEntities.add(livingEntity.getUniqueId());
        new SoundEffect(Sound.ENTITY_SILVERFISH_DEATH, 1f, 0.5f).play(livingEntity.getLocation());
        new SoundEffect(Sound.ENTITY_SILVERFISH_DEATH, 1f, 0.5f).play(location);
        this.effectManager.addEffect(livingEntity,
                caster,
                EffectTypes.WEAKNESS,
                "Pestilence",
                weaknessLevel,
                (long) (weaknessDuration * 1000));
        struck.accept(livingEntity);

        // Redirect if possible, otherwise, remove
        final List<LivingEntity> nearby = UtilEntity.getNearbyEnemies(caster, location, radius);
        final Optional<LivingEntity> closest = nearby.stream()
                .filter(entity -> !hitEntities.contains(entity.getUniqueId()))
                .filter(entity -> !entity.equals(caster))
                .min(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(location)));

        Particle.TRIAL_OMEN.builder()
                .location(livingEntity.getLocation().add(0, livingEntity.getHeight() / 2, 0))
                .count(10)
                .offset(0.5, 0.5, 0.5)
                .speed(0.5)
                .receivers(location.getNearbyPlayers(60))
                .spawn();

        if (closest.isPresent()) {
            final LivingEntity target = closest.get();
            final Location targetLoc = target.getLocation().add(0, target.getHeight() / 2, 0);
            final Vector direction = targetLoc.toVector().subtract(location.toVector());
            redirect(direction); // this normalizes it, don't do it twice for performance
            lastTargetTime = System.currentTimeMillis();
        } else {
            this.markForRemoval = true;
        }

        return CollisionResult.CONTINUE; // Continue so it doesn't stop the ray
    }

    @Override
    public boolean isFinished() {
        return isMarkForRemoval() || isExpired();
    }

    @Override
    public void finish() {
        markForRemoval = true;
    }

    @Override
    public void discard() {
        markForRemoval = true;
    }
}
