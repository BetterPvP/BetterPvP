package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import com.google.common.base.Preconditions;

/**
 * How one use of a projectile skill fires: how many projectiles, spread over what cone, and what each one carries.
 * {@link ProjectileVolley} turns the count and spread into directions; the skill reads the rest in
 * {@link ProjectileSkill#launch} and applies it to each projectile it fires.
 * <p>
 * Without augments every skill fires {@link #SINGLE}, which changes nothing. Augments (CLANS-220) set the rest:
 * Multishot the count, spread and damage multiplier, Pierce the pierces, Chain the jumps.
 *
 * @param count            projectiles fired, at least 1
 * @param spread           the whole cone the projectiles are spread over, in degrees; unused for a single projectile
 * @param damageMultiplier what each projectile's damage is multiplied by
 * @param pierces          extra targets each projectile passes through before it stops, for skills that stop on the
 *                         first hit
 * @param chains           times each projectile jumps on to a nearby target after it hits
 */
public record ProjectileModifiers(int count, double spread, double damageMultiplier, int pierces, int chains) {

    /** One projectile straight ahead, as every skill fired before augments. */
    public static final ProjectileModifiers SINGLE = new ProjectileModifiers(1, 0, 1, 0, 0);

    public ProjectileModifiers {
        Preconditions.checkArgument(count >= 1, "count must be at least 1: %s", count);
        Preconditions.checkArgument(spread >= 0, "spread must not be negative: %s", spread);
        Preconditions.checkArgument(damageMultiplier >= 0, "damageMultiplier must not be negative: %s", damageMultiplier);
        Preconditions.checkArgument(pierces >= 0, "pierces must not be negative: %s", pierces);
        Preconditions.checkArgument(chains >= 0, "chains must not be negative: %s", chains);
    }

    public ProjectileModifiers withCount(int count) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, chains);
    }

    public ProjectileModifiers withSpread(double spread) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, chains);
    }

    public ProjectileModifiers withDamageMultiplier(double damageMultiplier) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, chains);
    }

    public ProjectileModifiers withPierces(int pierces) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, chains);
    }

    public ProjectileModifiers withChains(int chains) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, chains);
    }

    /**
     * @return {@code damage} as one projectile deals it
     */
    public double damage(double damage) {
        return damage * damageMultiplier;
    }
}
