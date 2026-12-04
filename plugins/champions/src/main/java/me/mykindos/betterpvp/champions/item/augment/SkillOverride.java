package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What a behaviour override augment does to a skill (CLANS-219): the behaviour that runs instead of the skill's own,
 * for a player who has the augment socketed where the skill reads it. Everyone else keeps the skill's own behaviour,
 * because the replacement only goes in that player's chain.
 * <p>
 * <b>Bound with its augment.</b> Each override augment contributes one with {@code @Binds @IntoSet SkillOverride} (or
 * {@code @Provides @IntoSet} with one of the factories here), and {@link AugmentSkillOverrides} reads the set. A skill
 * doesn't own its overrides: it would have to know every augment that rewrites it, and a generic override applies to
 * many skills.
 * <p>
 * <b>Target.</b> The augment's own target and requirement ({@link SkillAugment#appliesTo}) already decide which skills
 * it can affect. {@link #targets} narrows that to the skills this implementation can actually replace, such as the
 * projectile skills on the shared launch path (CLANS-218). An override with no implementation for a skill does nothing
 * to it, and doesn't stop another override from applying.
 * <p>
 * <b>Replacement.</b> {@link #replace} is asked once per skill and tier, and its answer is kept: the same binding is
 * used for every player with that tier, so their chain is kept while it applies. Build it on {@link SkillInteraction}
 * (skill-specific: rewrite the skill) or {@link WrappingSkillInteraction} (generic: wrap the skill's own behaviour),
 * so the skill's level, config, stat lookup, use event, gates and costs still apply, and level and stat augments still
 * work with it.
 * <p>
 * <b>Its own numbers.</b> An override may also change the skill's stats while it applies, such as Multishot's
 * ×1.2 cooldown or Concentrated's smaller radius ({@link #stat}). These are read through the stat lookup for the player
 * the override applies to, after the stat augments, so descriptions and costs show them too.
 */
public interface SkillOverride {

    /**
     * @return the id of the augment this is the behaviour of, such as {@code shadowstep}
     */
    @NotNull String getAugmentId();

    /**
     * @param skill a skill the augment applies to
     * @return whether this can replace that skill's behaviour
     */
    boolean targets(@NotNull Skill skill);

    /**
     * Builds the behaviour to run instead of {@code base}. Asked once per skill and tier; the answer is kept.
     *
     * @param base the skill's own behaviour, which a generic override wraps
     * @param tier the augment tier socketed, for its values
     * @return the replacement, which must be for {@code base}'s skill; null if this can't replace it after all
     */
    @Nullable SkillInteractionBinding replace(@NotNull SkillInteractionBinding base, @NotNull SkillAugmentTier tier);

    /**
     * How this override changes one of the skill's numbers for a player it applies to: its own multipliers, which
     * come after the stat augments (see Stacking in {@code docs/SKILL_AUGMENTS.md}).
     *
     * @param player the player the override applies to
     * @param skill  the skill
     * @param stat   the number read
     * @param tier   the augment tier socketed
     * @return the change, {@link SkillStatModification#NONE} by default
     */
    default @NotNull SkillStatModification stat(@NotNull Player player, @NotNull Skill skill, @NotNull SkillStat stat,
                                                @NotNull SkillAugmentTier tier) {
        return SkillStatModification.NONE;
    }

    /**
     * @param stats how the override changes the skill's numbers while it applies
     * @return this override, with those changes as its {@link #stat}
     */
    default @NotNull SkillOverride withStats(@NotNull StatChange stats) {
        final SkillOverride self = this;
        return new SkillOverride() {
            @Override
            public @NotNull String getAugmentId() {
                return self.getAugmentId();
            }

            @Override
            public boolean targets(@NotNull Skill skill) {
                return self.targets(skill);
            }

            @Override
            public @Nullable SkillInteractionBinding replace(@NotNull SkillInteractionBinding base,
                                                             @NotNull SkillAugmentTier tier) {
                return self.replace(base, tier);
            }

            @Override
            public @NotNull SkillStatModification stat(@NotNull Player player, @NotNull Skill skill,
                                                       @NotNull SkillStat stat, @NotNull SkillAugmentTier tier) {
                return self.stat(player, skill, stat, tier).and(stats.change(player, skill, stat, tier));
            }

            @Override
            public String toString() {
                return self.toString();
            }
        };
    }

    /**
     * How an override changes a skill's numbers; see {@link #stat}.
     */
    @FunctionalInterface
    interface StatChange {

        @NotNull SkillStatModification change(@NotNull Player player, @NotNull Skill skill, @NotNull SkillStat stat,
                                              @NotNull SkillAugmentTier tier);

        /**
         * @return a change that multiplies the one stat by the augment's value {@code valueName}
         */
        static @NotNull StatChange multiplier(@NotNull SkillStat stat, @NotNull String valueName) {
            return (player, skill, read, tier) -> read == stat
                    ? SkillStatModification.multiplier(tier.getAugment().value(valueName, tier.getTier()))
                    : SkillStatModification.NONE;
        }

        /**
         * @return a change that adds the augment's value {@code valueName} to the one stat
         */
        static @NotNull StatChange flat(@NotNull SkillStat stat, @NotNull String valueName) {
            return (player, skill, read, tier) -> read == stat
                    ? SkillStatModification.flat(tier.getAugment().value(valueName, tier.getTier()))
                    : SkillStatModification.NONE;
        }

        /**
         * @return this change followed by {@code other}
         */
        default @NotNull StatChange and(@NotNull StatChange other) {
            return (player, skill, stat, tier) -> change(player, skill, stat, tier)
                    .and(other.change(player, skill, stat, tier));
        }
    }

    /**
     * A skill-specific override: {@code replacement} rewrites the one skill it is for.
     *
     * @param augmentId   the augment's id
     * @param skill       the skill it rewrites
     * @param replacement builds the behaviour for a tier
     */
    static @NotNull SkillOverride ofSkill(@NotNull String augmentId, @NotNull Skill skill,
                                          @NotNull Function<@NotNull SkillAugmentTier,
                                                  @NotNull SkillInteractionBinding> replacement) {
        return of(augmentId, candidate -> candidate == skill, (base, tier) -> replacement.apply(tier));
    }

    /**
     * A generic override: {@code wrap} builds the behaviour around the skill's own, for every skill {@code targets}
     * accepts. Only skills on the interaction system can be wrapped.
     *
     * @param augmentId the augment's id
     * @param targets   the skills it can wrap
     * @param wrap      builds the wrapper around a skill's own behaviour for a tier
     */
    static @NotNull SkillOverride wrapping(@NotNull String augmentId, @NotNull Predicate<@NotNull Skill> targets,
                                           @NotNull BiFunction<@NotNull SkillInteraction<?>, @NotNull SkillAugmentTier,
                                                   @Nullable SkillInteractionBinding> wrap) {
        return of(augmentId, targets, (base, tier) -> base instanceof SkillInteraction<?> interaction
                ? wrap.apply(interaction, tier) : null);
    }

    /**
     * @param augmentId the augment's id
     * @param targets   the skills it can replace
     * @param replace   builds the replacement from the skill's own behaviour and the tier
     */
    static @NotNull SkillOverride of(@NotNull String augmentId, @NotNull Predicate<@NotNull Skill> targets,
                                     @NotNull BiFunction<@NotNull SkillInteractionBinding, @NotNull SkillAugmentTier,
                                             @Nullable SkillInteractionBinding> replace) {
        final String id = SkillAugment.normaliseId(augmentId);
        return new SkillOverride() {
            @Override
            public @NotNull String getAugmentId() {
                return id;
            }

            @Override
            public boolean targets(@NotNull Skill skill) {
                return targets.test(skill);
            }

            @Override
            public @Nullable SkillInteractionBinding replace(@NotNull SkillInteractionBinding base,
                                                             @NotNull SkillAugmentTier tier) {
                return replace.apply(base, tier);
            }

            @Override
            public String toString() {
                return "SkillOverride[" + id + "]";
            }
        };
    }
}
