package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainOverride;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The behaviour override framework (CLANS-219): replaces a skill's behaviour in one player's chain with the
 * {@link SkillOverride} of the override augment they have socketed where that skill reads augments. The skill is a
 * singleton shared by every player, so nothing about it is switched off: the player with the augment gets a different
 * node in their chain for the skill's slot, and the skill's own interaction is never offered their inputs. Everyone
 * else's chain holds the skill's own.
 * <p>
 * <b>From sockets.</b> The augments come from {@link AugmentResolver}: the held weapon's for an active skill, the worn
 * armour's for a passive. The override follows the item, so there is no per-player registration, and
 * {@link SkillChainProvider} asks again whenever the held item, armour, build or role changes, which swaps the node
 * and cancels whatever ran in the old one (mid-channel or mid-toggle included).
 * <p>
 * <b>One override per skill.</b> When several apply (only possible across armour pieces, see
 * {@code docs/SKILL_AUGMENTS.md}), the winner is the first, in this order, whose implementation for the skill
 * replaces the skill's own behaviour (a {@link SkillOverride#replace} may decline): skill-specific before generic,
 * then higher rarity, then the order the augments were found (main hand, then helmet, chestplate, leggings, boots).
 * The others do nothing. {@link #getApplied} picks the same way from the skill's own behaviour, so the override's
 * numbers ({@link OverrideStatModifier}) go with the behaviour that actually runs.
 * <p>
 * Each replacement is built once per skill, override and tier and then reused, so the chain of a player who keeps the
 * same augment is kept.
 */
@Singleton
public class AugmentSkillOverrides implements SkillChainOverride {

    /** Skill-specific first, then higher rarity; a stable sort keeps the found order last. */
    private static final Comparator<AugmentContext.ActiveAugment> PRECEDENCE = Comparator
            .comparing((AugmentContext.ActiveAugment active) -> active.augment().getKind() != AugmentKind.SKILL_OVERRIDE)
            .thenComparing(active -> -active.tier().getRarity().ordinal());

    private final BiFunction<@NotNull Player, @NotNull Skill, @NotNull AugmentContext> augments;
    private final Function<@NotNull Skill, @Nullable SkillInteractionBinding> own;
    private final Map<AugmentId, List<SkillOverride>> byAugment;
    private final Map<Replacement, Optional<SkillInteractionBinding>> replacements = new ConcurrentHashMap<>();

    /** One replacement: an override's behaviour for one skill's own behaviour, at one tier. */
    private record Replacement(@NotNull SkillOverride override, @NotNull SkillInteractionBinding base, int tier) {
    }

    /**
     * @param resolver     the augments that apply; a provider, because the resolver clears its cache through
     *                     {@link SkillChainProvider}, which reads this
     * @param interactions each skill's own behaviour, the one {@link SkillChainProvider} offers to override; a
     *                     provider, because interactions read their stats through this
     * @param overrides    every override augment's behaviour
     */
    @Inject
    AugmentSkillOverrides(Provider<AugmentResolver> resolver, Provider<Set<SkillInteraction<?>>> interactions,
                          Set<SkillOverride> overrides) {
        this((player, skill) -> resolver.get().getAugments(player, skill), ownBindings(interactions::get), overrides);
    }

    /**
     * @param augments  the augments that apply to a player's skill
     * @param own       each skill's own behaviour, null for a skill not on interactions
     * @param overrides every override augment's behaviour
     */
    public AugmentSkillOverrides(BiFunction<@NotNull Player, @NotNull Skill, @NotNull AugmentContext> augments,
                                 Function<@NotNull Skill, @Nullable SkillInteractionBinding> own,
                                 Collection<SkillOverride> overrides) {
        this.augments = augments;
        this.own = own;
        final Map<AugmentId, List<SkillOverride>> grouped = new LinkedHashMap<>();
        for (SkillOverride override : overrides) {
            grouped.computeIfAbsent(override.getAugmentId(), id -> new ArrayList<>()).add(override);
        }
        grouped.replaceAll((id, list) -> List.copyOf(list));
        this.byAugment = Map.copyOf(grouped);
    }

    /**
     * @param bindings each skill's own behaviour, read once when first asked
     * @return a lookup of a skill's own behaviour among {@code bindings}
     */
    public static @NotNull Function<@NotNull Skill, @Nullable SkillInteractionBinding> ownBindings(
            @NotNull Supplier<? extends Collection<? extends SkillInteractionBinding>> bindings) {
        final AtomicReference<Map<Skill, SkillInteractionBinding>> memo = new AtomicReference<>();
        return skill -> {
            Map<Skill, SkillInteractionBinding> bySkill = memo.get();
            if (bySkill == null) {
                final Map<Skill, SkillInteractionBinding> built = new HashMap<>();
                bindings.get().forEach(binding -> built.putIfAbsent(binding.getSkill(), binding));
                bySkill = Map.copyOf(built);
                memo.set(bySkill);
            }
            return bySkill.get(skill);
        };
    }

    @Override
    public @Nullable SkillInteractionBinding override(@NotNull Player player, @NotNull Skill skill,
                                                      @NotNull SkillType slot, @NotNull SkillInteractionBinding base) {
        final Chosen chosen = choose(player, skill, base);
        return chosen == null ? null : chosen.replacement();
    }

    /**
     * @param player the player
     * @param skill  one of their skills
     * @return the override augment that rewrites the skill for the player right now, if any
     */
    public @NotNull Optional<AugmentContext.ActiveAugment> getWinner(@NotNull Player player, @NotNull Skill skill) {
        return getApplied(player, skill).map(Applied::augment);
    }

    /**
     * @param player the player
     * @param skill  one of their skills
     * @return the override that rewrites the skill for the player right now, with the augment it is for, if any:
     * the one {@link #override} puts in their chain in place of the skill's own behaviour
     */
    public @NotNull Optional<Applied> getApplied(@NotNull Player player, @NotNull Skill skill) {
        if (byAugment.isEmpty()) {
            return Optional.empty();
        }
        final SkillInteractionBinding base = own.apply(skill);
        if (base == null) {
            return Optional.empty(); // Nothing to override: the chain never asks for it
        }
        return Optional.ofNullable(choose(player, skill, base)).map(Chosen::applied);
    }

    /** The override that replaces a skill's behaviour, and what it replaces it with. */
    private record Chosen(@NotNull Applied applied, @NotNull SkillInteractionBinding replacement) {
    }

    /**
     * @return the first override, in precedence order, that replaces {@code base}; null if none does
     */
    private @Nullable Chosen choose(@NotNull Player player, @NotNull Skill skill,
                                    @NotNull SkillInteractionBinding base) {
        if (byAugment.isEmpty()) {
            return null;
        }
        for (AugmentContext.ActiveAugment candidate : candidates(player, skill)) {
            for (SkillOverride override : implementations(candidate, skill)) {
                final SkillInteractionBinding replacement = replacement(override, base, candidate.tier());
                if (replacement != null) {
                    return new Chosen(new Applied(override, candidate), replacement);
                }
            }
        }
        return null;
    }

    /**
     * An override that applies to a player's skill.
     *
     * @param override the behaviour
     * @param augment  the augment and tier it comes from
     */
    public record Applied(@NotNull SkillOverride override, @NotNull AugmentContext.ActiveAugment augment) {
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

    private @NotNull List<SkillOverride> implementations(@NotNull AugmentContext.ActiveAugment candidate,
                                                         @NotNull Skill skill) {
        final List<SkillOverride> all = byAugment.getOrDefault(candidate.augment().getAugmentId(), List.of());
        if (all.isEmpty()) {
            return all;
        }
        return all.stream().filter(override -> override.targets(skill)).toList();
    }

    private @Nullable SkillInteractionBinding replacement(@NotNull SkillOverride override,
                                                          @NotNull SkillInteractionBinding base,
                                                          @NotNull SkillAugmentTier tier) {
        return replacements.computeIfAbsent(new Replacement(override, base, tier.getTier()), key -> {
            final SkillInteractionBinding built = override.replace(base, tier);
            Preconditions.checkState(built == null || built.getSkill() == base.getSkill(),
                    "%s replaced %s with the behaviour of %s", override, base.getSkill().getName(),
                    built == null ? null : built.getSkill().getName());
            return Optional.ofNullable(built);
        }).orElse(null);
    }
}
