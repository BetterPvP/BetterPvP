package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;
import java.util.function.Function;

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
 * <b>Only behaviour.</b> Which skills the override rewrites and the numbers it changes there are plain data on its
 * augment ({@link SkillAugment#rewrites}, {@link OverrideStats}), so the stat lookup can read them without building
 * this, which is built from the skills' interactions.
 * <p>
 * <b>Replacement.</b> {@link #replace} is asked once per skill and tier, and its answer is kept: the same binding is
 * used for every player with that tier, so their chain is kept while it applies. Build it on {@link SkillInteraction}
 * (skill-specific: rewrite the skill) or {@link WrappingSkillInteraction} (generic: wrap the skill's own behaviour),
 * so the skill's level, config, stat lookup, use event, gates and costs still apply, and level and stat augments still
 * work with it.
 */
public interface SkillOverride {

    /**
     * @return the id of the augment this is the behaviour of, such as {@link GenericAugments#MULTISHOT}
     */
    @NotNull AugmentId getAugmentId();

    /**
     * Builds the behaviour to run instead of {@code base}. Asked once per skill and tier; the answer is kept.
     *
     * @param base the skill's own behaviour, for a skill the augment {@link SkillAugment#rewrites rewrites}, which a
     *             generic override wraps
     * @param tier the augment tier socketed, for its values
     * @return the replacement, which must be for {@code base}'s skill; null only if the augment's
     * {@link SkillAugment#rewrites} let through a skill this can't replace, which is a bug
     */
    @Nullable SkillInteractionBinding replace(@NotNull SkillInteractionBinding base, @NotNull SkillAugmentTier tier);

    /**
     * A skill-specific override: {@code replacement} rewrites the one skill it is for.
     *
     * @param augmentId   the augment's id
     * @param skill       the skill it rewrites
     * @param replacement builds the behaviour for a tier
     */
    static @NotNull SkillOverride ofSkill(@NotNull AugmentId augmentId, @NotNull Skill skill,
                                          @NotNull Function<@NotNull SkillAugmentTier,
                                                  @NotNull SkillInteractionBinding> replacement) {
        return of(augmentId, (base, tier) -> base.getSkill() == skill ? replacement.apply(tier) : null);
    }

    /**
     * A generic override: {@code wrap} builds the behaviour around the skill's own. Only skills on the interaction
     * system can be wrapped. The skill's own behaviour comes as a {@code SkillInteraction<Skill>}, so a wrapper's
     * {@code Factory<Skill>} builds around any skill's.
     *
     * @param augmentId the augment's id
     * @param wrap      builds the wrapper around a skill's own behaviour for a tier
     */
    @SuppressWarnings("unchecked")
    static @NotNull SkillOverride wrapping(@NotNull AugmentId augmentId,
                                           @NotNull BiFunction<@NotNull SkillInteraction<Skill>,
                                                   @NotNull SkillAugmentTier, @Nullable SkillInteractionBinding> wrap) {
        // A wrapper only ever hands the base its own skill, so reading it as any skill's is safe
        return of(augmentId, (base, tier) -> base instanceof SkillInteraction<?> interaction
                ? wrap.apply((SkillInteraction<Skill>) interaction, tier) : null);
    }

    /**
     * @param augmentId the augment's id
     * @param replace   builds the replacement from the skill's own behaviour and the tier
     */
    static @NotNull SkillOverride of(@NotNull AugmentId augmentId,
                                     @NotNull BiFunction<@NotNull SkillInteractionBinding, @NotNull SkillAugmentTier,
                                             @Nullable SkillInteractionBinding> replace) {
        return new SkillOverride() {
            @Override
            public @NotNull AugmentId getAugmentId() {
                return augmentId;
            }

            @Override
            public @Nullable SkillInteractionBinding replace(@NotNull SkillInteractionBinding base,
                                                             @NotNull SkillAugmentTier tier) {
                return replace.apply(base, tier);
            }

            @Override
            public String toString() {
                return "SkillOverride[" + augmentId + "]";
            }
        };
    }
}
