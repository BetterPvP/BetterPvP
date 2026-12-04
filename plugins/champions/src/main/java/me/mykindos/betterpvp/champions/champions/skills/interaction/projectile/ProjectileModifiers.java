package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import com.google.common.base.Preconditions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * How one use of a projectile skill fires: how many projectiles, spread over what cone, and what each one carries.
 * {@link ProjectileVolley} turns the count and spread into directions; the skill reads the rest in
 * {@link ProjectileSkill#launch} and applies it to each projectile it fires.
 * <p>
 * Without augments every skill fires {@link #SINGLE}, which changes nothing. The projectile augments (CLANS-220) set
 * the rest: Multishot the count, spread, damage multiplier and {@link #sharedHits}, Pierce the pierces, Chain the
 * jumps.
 *
 * @param count            projectiles fired, at least 1
 * @param spread           the whole cone the projectiles are spread over, in degrees; unused for a single projectile
 * @param damageMultiplier what each projectile's damage is multiplied by
 * @param pierces          extra targets each projectile passes through before it stops, for skills that stop on the
 *                         first hit
 * @param pierceDamage     what the damage of each hit after the first is multiplied by, for pierces
 * @param chains           times each projectile jumps on to a nearby target after it hits
 * @param chainRange       how far a jump reaches, in blocks
 * @param chainStrength    what each jump's damage is multiplied by, compounding per jump
 * @param sharedHits       the targets this use has hit, shared by all its projectiles so a target is hit by at most
 *                         one of them; null when each projectile keeps its own
 */
public record ProjectileModifiers(int count, double spread, double damageMultiplier, int pierces, double pierceDamage,
                                  int chains, double chainRange, double chainStrength,
                                  @Nullable Set<UUID> sharedHits) {

    /** One projectile straight ahead, as every skill fired before augments. */
    public static final ProjectileModifiers SINGLE = new ProjectileModifiers(1, 0, 1, 0, 1, 0, 0, 1, null);

    public ProjectileModifiers {
        Preconditions.checkArgument(count >= 1, "count must be at least 1: %s", count);
        Preconditions.checkArgument(spread >= 0, "spread must not be negative: %s", spread);
        Preconditions.checkArgument(damageMultiplier >= 0, "damageMultiplier must not be negative: %s", damageMultiplier);
        Preconditions.checkArgument(pierces >= 0, "pierces must not be negative: %s", pierces);
        Preconditions.checkArgument(pierceDamage >= 0, "pierceDamage must not be negative: %s", pierceDamage);
        Preconditions.checkArgument(chains >= 0, "chains must not be negative: %s", chains);
        Preconditions.checkArgument(chainRange >= 0, "chainRange must not be negative: %s", chainRange);
        Preconditions.checkArgument(chainStrength >= 0, "chainStrength must not be negative: %s", chainStrength);
    }

    public ProjectileModifiers withCount(int count) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, pierceDamage, chains, chainRange,
                chainStrength, sharedHits);
    }

    public ProjectileModifiers withSpread(double spread) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, pierceDamage, chains, chainRange,
                chainStrength, sharedHits);
    }

    public ProjectileModifiers withDamageMultiplier(double damageMultiplier) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, pierceDamage, chains, chainRange,
                chainStrength, sharedHits);
    }

    /**
     * @param pierces      extra targets each projectile passes through
     * @param pierceDamage what each hit after the first does, as a multiplier
     */
    public ProjectileModifiers withPierces(int pierces, double pierceDamage) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, pierceDamage, chains, chainRange,
                chainStrength, sharedHits);
    }

    public ProjectileModifiers withPierces(int pierces) {
        return withPierces(pierces, pierceDamage);
    }

    /**
     * @param chains   jumps after each hit
     * @param range    how far a jump reaches
     * @param strength what each jump's damage is multiplied by
     */
    public ProjectileModifiers withChains(int chains, double range, double strength) {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, pierceDamage, chains, range,
                strength, sharedHits);
    }

    public ProjectileModifiers withChains(int chains) {
        return withChains(chains, chainRange, chainStrength);
    }

    /**
     * @return these modifiers with a fresh set of hits that every projectile of the use shares
     */
    public ProjectileModifiers withSharedHits() {
        return new ProjectileModifiers(count, spread, damageMultiplier, pierces, pierceDamage, chains, chainRange,
                chainStrength, new HashSet<>());
    }

    /**
     * @return the set one projectile records its hits in: the use's shared one, or a new one of its own
     */
    public @NotNull Set<UUID> hitSet() {
        return sharedHits != null ? sharedHits : new HashSet<>();
    }

    /**
     * @return {@code damage} as one projectile deals it
     */
    public double damage(double damage) {
        return damage * damageMultiplier;
    }

    /**
     * @param damage what the projectile deals, already through {@link #damage}
     * @param hit    which hit of the projectile this is, from 0
     * @return what that hit deals: the first in full, each one after it through {@link #pierceDamage}
     */
    public double hitDamage(double damage, int hit) {
        return hit == 0 ? damage : damage * pierceDamage;
    }
}
