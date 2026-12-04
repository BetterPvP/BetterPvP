package me.mykindos.betterpvp.champions.champions.skills.skills.knight.data;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The axe Boomerang throws (CLANS-220): it flies out to its full range, passing through every enemy on the way and
 * hitting each once, then turns and flies back to the knight, hitting each enemy it meets once more. Every hit is the
 * axe's damage times the augment's {@code damage}. A block still turns it back early, as Magnetic Axe's does.
 */
@Getter
public class BoomerangAxeProjectile extends AxeProjectile {

    /** How far the axe flies out before it turns back, in blocks. */
    public static final double RANGE = 16;

    private final Location origin;
    private final double multiplier;
    private final Set<UUID> hitOut = new HashSet<>();
    private final Set<UUID> hitBack = new HashSet<>();

    public BoomerangAxeProjectile(Player caster, double hitboxSize, Location location, long aliveTime, ItemStack axe,
                                  int slot, double damage, double speed, Skill skill,
                                  DamageEventProcessor damageEventProcessor, double multiplier) {
        super(caster, hitboxSize, location, aliveTime, axe, slot, damage, speed, skill, damageEventProcessor);
        this.origin = location.clone();
        this.multiplier = multiplier;
    }

    /** @return the damage of each hit */
    public double getHitDamage() {
        return getDamage() * multiplier;
    }

    /** On the way out an enemy is hit once and the axe flies on; a block turns it back. */
    @Override
    protected CollisionResult onCollide(RayTraceResult result) {
        if (result.getHitEntity() instanceof LivingEntity damagee) {
            hitOnTheWayOut(damagee);
            return CollisionResult.CONTINUE;
        }
        return CollisionResult.IMPACT;
    }

    /**
     * At full range the axe turns back. This is checked before the tick, never inside it, so it can't impact twice
     * (the tick's own collision check would impact again).
     */
    @Override
    public void tick() {
        if (!impacted && reachedRange()) {
            impact();
        }
        super.tick();
    }

    /** @return whether the axe has flown its full range out */
    boolean reachedRange() {
        return location.getWorld() == origin.getWorld() && location.distanceSquared(origin) >= RANGE * RANGE;
    }

    @Override
    protected void onTick() {
        super.onTick();
        if (impacted) {
            hitOnTheWayBack();
        }
    }

    /** Turning back hits nothing by itself: the axe hits on the way out and back. */
    @Override
    protected void onImpact(Location location, RayTraceResult result) {
        if (result.getHitEntity() == null) {
            super.onImpact(location, result); // the block's sound and particles, if it hit one
        }
    }

    /** Hits {@code damagee} unless the axe already hit them on the way out. */
    void hitOnTheWayOut(LivingEntity damagee) {
        if (hitOut.add(damagee.getUniqueId())) {
            strike(damagee, getHitDamage());
        }
    }

    /** Hits every enemy the returning axe touches that it hasn't hit on the way back yet. */
    void hitOnTheWayBack() {
        for (Entity entity : location.getWorld().getNearbyEntities(location, hitboxSize + 0.5, hitboxSize + 0.9,
                hitboxSize + 0.5)) {
            if (entity instanceof LivingEntity damagee && canCollideWith(entity)
                    && hitBack.add(damagee.getUniqueId())) {
                strike(damagee, getHitDamage());
            }
        }
    }
}
