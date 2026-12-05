package me.mykindos.betterpvp.champions.item.augment.override;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrowSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileOverride;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.item.augment.AugmentId;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride.StatChange;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
import java.util.function.UnaryOperator;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.COOLDOWN_MULTIPLIER;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DAMAGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DELAY;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.JUMPS;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.PIERCES;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.PROJECTILES;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RADIUS_MULTIPLIER;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RANGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.SPREAD;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.STRENGTH;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.STRENGTH_INCREASE;
import static me.mykindos.betterpvp.champions.item.augment.GenericAugments.CHAIN;
import static me.mykindos.betterpvp.champions.item.augment.GenericAugments.CONCENTRATED;
import static me.mykindos.betterpvp.champions.item.augment.GenericAugments.ECHO;
import static me.mykindos.betterpvp.champions.item.augment.GenericAugments.MULTISHOT;
import static me.mykindos.betterpvp.champions.item.augment.GenericAugments.PIERCE;

/**
 * The generic behaviour overrides of the first wave (CLANS-220), each of which works on every skill it targets that
 * runs on interactions, rather than rewriting one skill. Their augments ({@link GenericAugments}) say which skills
 * they rewrite: the augment's own target and requirement (its tag, or Echo's "cooldown skill that is no toggle,
 * channel or movement"), narrowed to the skills whose behaviour can be wrapped the way it needs, so an override that
 * can't change a skill never claims it (and its lore says so).
 * <p>
 * <b>Projectile augments</b> go through the shared launch path (CLANS-218): each one is a {@link ProjectileOverride}
 * with its own change to the use's {@link ProjectileModifiers}.
 * <ul>
 *     <li><b>Multishot</b> adds projectiles to whatever the skill fires (so a skill that fires one fires 3, and one
 *     that already fires several fires 2 more), spread over its cone or the skill's own, whichever is wider. Each
 *     does less damage, and the projectiles of one use share their hits: a target is hit by at most one of them.
 *     Cooldown ×1.2. A skill whose effect hangs on its one projectile (Roped Arrow, which pulls the ranger to where
 *     it lands) allows no extra ones, so it doesn't target it.</li>
 *     <li><b>Pierce</b> lets each projectile pass through more enemies, each pass at reduced damage. Skills whose
 *     projectiles already pass through everything (Phantom Blade) gain nothing, so it doesn't target them.</li>
 *     <li><b>Chain</b> makes each hit jump on to the nearest enemy not yet hit, at reduced damage per jump.</li>
 * </ul>
 * Prepared-arrow skills (Silencing Arrow and the like) are on the same path: the augment changes the shot the player
 * readies ({@link PreparedArrowSkillInteraction}).
 * <p>
 * <b>Echo</b> casts the skill again a moment later at reduced strength ({@link EchoInteraction}), except a prepared
 * arrow, whose use only readies the next shot; <b>Concentrated</b>
 * shrinks the skill's area and raises its damage ({@link ConcentratedInteraction}). Their multipliers are stat
 * changes, so they show in the skill's description and costs for the player they apply to.
 */
@Module
public interface GenericOverrides {

    @Provides
    @IntoSet
    static SkillOverride multishot() {
        return projectile(MULTISHOT, tier -> {
            final int extra = (int) tier.value(PROJECTILES) - 1;
            final double spread = tier.value(SPREAD);
            final double damage = tier.value(DAMAGE);
            return modifiers -> modifiers.withCount(modifiers.count() + Math.max(0, extra))
                    .withSpread(Math.max(modifiers.spread(), spread))
                    .withDamageMultiplier(modifiers.damageMultiplier() * damage)
                    .withSharedHits();
        }).withStats(StatChange.multiplier(SkillStat.COOLDOWN, COOLDOWN_MULTIPLIER));
    }

    @Provides
    @IntoSet
    static SkillOverride pierce() {
        return projectile(PIERCE, tier -> {
            final int pierces = (int) tier.value(PIERCES);
            final double damage = tier.value(DAMAGE);
            return modifiers -> modifiers.withPierces(modifiers.pierces() + pierces, damage);
        });
    }

    @Provides
    @IntoSet
    static SkillOverride chain() {
        return projectile(CHAIN, tier -> {
            final int jumps = (int) tier.value(JUMPS);
            final double range = tier.value(RANGE);
            final double strength = tier.value(STRENGTH);
            return modifiers -> modifiers.withChains(modifiers.chains() + jumps, range, strength);
        });
    }

    @Provides
    @IntoSet
    static SkillOverride echo(SkillInteractions interactions, Echoes echoes) {
        return SkillOverride.wrapping(ECHO, (base, tier) -> echo(base, tier, echoes))
                .withStats(StatChange.multiplier(SkillStat.COOLDOWN, COOLDOWN_MULTIPLIER)
                        .and((player, skill, stat, tier) -> {
                            if (stat != SkillStat.DAMAGE && stat != SkillStat.HEALING && stat != SkillStat.DURATION
                                    || !echoes.isEchoing(player, skill)
                                    || interactions.get(skill) instanceof ProjectileSkillInteraction<?, ?>) {
                                return SkillStatModification.NONE;
                            }
                            return SkillStatModification.multiplier(
                                    tier.value(STRENGTH));
                        }));
    }

    @Provides
    @IntoSet
    static SkillOverride concentrated() {
        return SkillOverride.wrapping(CONCENTRATED, (base, tier) -> new ConcentratedInteraction<>(base))
                .withStats(StatChange.multiplier(SkillStat.RADIUS, RADIUS_MULTIPLIER)
                        .and((player, skill, stat, tier) -> stat == SkillStat.DAMAGE || stat == SkillStat.HEALING
                                ? SkillStatModification.multiplier(
                                1 + tier.value(STRENGTH_INCREASE))
                                : SkillStatModification.NONE));
    }

    private static <S extends Skill> @NotNull EchoInteraction<S> echo(@NotNull SkillInteraction<S> base,
                                                                      @NotNull SkillAugmentTier tier,
                                                                      @NotNull Echoes echoes) {
        return new EchoInteraction<>(base, tier.value(DELAY),
                tier.value(STRENGTH), echoes);
    }

    /**
     * A projectile augment: wraps each projectile skill its augment rewrites so every use's modifiers go through
     * {@code change}.
     *
     * @param change the change to the modifiers, for a tier
     */
    static @NotNull SkillOverride projectile(@NotNull AugmentId augmentId,
                                             @NotNull Function<SkillAugmentTier, UnaryOperator<ProjectileModifiers>> change) {
        return SkillOverride.wrapping(augmentId, (base, tier) -> wrapProjectile(base, change.apply(tier)));
    }

    private static <S extends Skill> @Nullable ProjectileOverride<S> wrapProjectile(
            @NotNull SkillInteraction<S> base, @NotNull UnaryOperator<ProjectileModifiers> change) {
        if (!(base instanceof ProjectileSkillInteraction<S, ?> projectile)) {
            return null;
        }
        return new ProjectileOverride<>(projectile, change);
    }
}
