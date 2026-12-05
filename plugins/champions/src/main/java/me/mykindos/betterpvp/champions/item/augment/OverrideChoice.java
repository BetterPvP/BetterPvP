package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractions;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Which behaviour override augment rewrites a player's skill right now (CLANS-219). {@link AugmentSkillOverrides}
 * puts its behaviour in the player's chain, {@link OverrideStatModifier} applies its numbers and the skill screen
 * names it, all from this one choice, so the three always agree.
 * <p>
 * <b>One override per skill.</b> When several apply (only possible across armour pieces, see
 * {@code docs/SKILL_AUGMENTS.md}), the winner is the first, in this order, that {@link SkillAugment#rewrites rewrites}
 * the skill's own behaviour: skill-specific before generic, then higher rarity, then the order the augments were found
 * (main hand, then helmet, chestplate, leggings, boots). The others do nothing, and so does one whose behaviour isn't
 * bound ({@link SkillAugmentTier#isImplemented}).
 * <p>
 * It reads only plain data: the augments that apply and whether each is implemented, each augment's say on which skills
 * it rewrites, and each skill's own interaction. Never the overrides' behaviour, which is built from interactions that
 * read the stats this feeds.
 */
@Singleton
public class OverrideChoice {

    /** Skill-specific first, then higher rarity; a stable sort keeps the found order last. */
    private static final Comparator<AugmentContext.ActiveAugment> PRECEDENCE = Comparator
            .comparing((AugmentContext.ActiveAugment active) -> active.augment().getKind() != AugmentKind.SKILL_OVERRIDE)
            .thenComparing(active -> -active.tier().getRarity().ordinal());

    private final BiFunction<@NotNull Player, @NotNull Skill, @NotNull AugmentContext> augments;
    private final Function<@NotNull Skill, @Nullable SkillInteractionBinding> own;

    @Inject
    OverrideChoice(AugmentResolver resolver, SkillInteractions interactions) {
        this(resolver::getAugments, interactions::get);
    }

    /**
     * @param augments the augments that apply to a player's skill
     * @param own      each skill's own behaviour, null for a skill not on interactions
     */
    public OverrideChoice(BiFunction<@NotNull Player, @NotNull Skill, @NotNull AugmentContext> augments,
                          Function<@NotNull Skill, @Nullable SkillInteractionBinding> own) {
        this.augments = augments;
        this.own = own;
    }

    /**
     * The override that rewrites a skill for a player, and the behaviour it replaces.
     *
     * @param augment the override augment and tier
     * @param own     the skill's own behaviour
     */
    public record Chosen(@NotNull AugmentContext.ActiveAugment augment, @NotNull SkillInteractionBinding own) {
    }

    /**
     * @param player the player
     * @param skill  one of their skills
     * @return the override augment that rewrites the skill for the player right now, if any
     */
    public @NotNull Optional<Chosen> choose(@NotNull Player player, @NotNull Skill skill) {
        final SkillInteractionBinding base = own.apply(skill);
        if (base == null) {
            return Optional.empty(); // Nothing to override: the chain never asks for it
        }
        for (AugmentContext.ActiveAugment candidate : candidates(player, skill)) {
            // One whose behaviour isn't bound yet does nothing, so it never blocks one that is
            if (candidate.tier().isImplemented() && candidate.augment().rewrites(skill, base)) {
                return Optional.of(new Chosen(candidate, base));
            }
        }
        return Optional.empty();
    }

    /**
     * @return the override augments that apply to the skill, most precedent first
     */
    private @NotNull List<AugmentContext.ActiveAugment> candidates(@NotNull Player player, @NotNull Skill skill) {
        final List<AugmentContext.ActiveAugment> overrides = augments.apply(player, skill).overrides();
        if (overrides.size() < 2) {
            return overrides;
        }
        final List<AugmentContext.ActiveAugment> sorted = new ArrayList<>(overrides);
        sorted.sort(PRECEDENCE);
        return sorted;
    }
}
