package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainOverride;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;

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
 * <b>One override per skill.</b> {@link OverrideChoice} picks the augment that rewrites the skill, and this builds
 * that augment's behaviour; the override's numbers ({@link OverrideStatModifier}) come from the same choice, so they
 * go with the behaviour that actually runs. Each override augment has one behaviour bound.
 * <p>
 * Each replacement is built once per skill, override and tier and then reused, so the chain of a player who keeps the
 * same augment is kept.
 */
@Singleton
public class AugmentSkillOverrides implements SkillChainOverride {

    private final OverrideChoice choice;
    private final Map<AugmentId, SkillOverride> byAugment;
    private final Map<Replacement, SkillInteractionBinding> replacements = new ConcurrentHashMap<>();

    /** One replacement: an override's behaviour for one skill's own behaviour, at one tier. */
    private record Replacement(@NotNull SkillOverride override, @NotNull SkillInteractionBinding base, int tier) {
    }

    /**
     * @param choice    which override augment rewrites a player's skill
     * @param overrides every override augment's behaviour
     */
    @Inject
    AugmentSkillOverrides(OverrideChoice choice, Set<SkillOverride> overrides) {
        final Map<AugmentId, SkillOverride> byId = new HashMap<>();
        for (SkillOverride override : overrides) {
            final SkillOverride previous = byId.put(override.getAugmentId(), override);
            Preconditions.checkState(previous == null, "Two behaviours are bound for augment %s",
                    override.getAugmentId());
        }
        this.choice = choice;
        this.byAugment = Map.copyOf(byId);
    }

    /**
     * @param augments  the augments that apply to a player's skill
     * @param own       each skill's own behaviour, null for a skill not on interactions
     * @param overrides every override augment's behaviour
     */
    public AugmentSkillOverrides(BiFunction<@NotNull Player, @NotNull Skill, @NotNull AugmentContext> augments,
                                 Function<@NotNull Skill, @Nullable SkillInteractionBinding> own,
                                 Collection<SkillOverride> overrides) {
        this(new OverrideChoice(augments, own), Set.copyOf(overrides));
    }

    @Override
    public @Nullable SkillInteractionBinding override(@NotNull Player player, @NotNull Skill skill,
                                                      @NotNull SkillType slot, @NotNull SkillInteractionBinding base) {
        final OverrideChoice.Chosen chosen = choice.choose(player, skill).orElse(null);
        if (chosen == null) {
            return null;
        }
        // An augment with no behaviour bound is never enabled (the registry marks it not implemented)
        final SkillOverride override = byAugment.get(chosen.augment().augment().getAugmentId());
        return override == null ? null : replacement(override, base, chosen.augment().tier());
    }

    /**
     * @param player the player
     * @param skill  one of their skills
     * @return the override augment that rewrites the skill for the player right now, if any
     */
    public @NotNull Optional<AugmentContext.ActiveAugment> getWinner(@NotNull Player player, @NotNull Skill skill) {
        return choice.choose(player, skill).map(OverrideChoice.Chosen::augment);
    }

    /**
     * @param player the player
     * @param skill  one of their skills
     * @return the override that rewrites the skill for the player right now, with the augment it is for, if any:
     * the one {@link #override} puts in their chain in place of the skill's own behaviour
     */
    public @NotNull Optional<Applied> getApplied(@NotNull Player player, @NotNull Skill skill) {
        return choice.choose(player, skill).flatMap(chosen ->
                Optional.ofNullable(byAugment.get(chosen.augment().augment().getAugmentId()))
                        .map(override -> new Applied(override, chosen.augment())));
    }

    /**
     * An override that applies to a player's skill.
     *
     * @param override the behaviour
     * @param augment  the augment and tier it comes from
     */
    public record Applied(@NotNull SkillOverride override, @NotNull AugmentContext.ActiveAugment augment) {
    }

    private @NotNull SkillInteractionBinding replacement(@NotNull SkillOverride override,
                                                         @NotNull SkillInteractionBinding base,
                                                         @NotNull SkillAugmentTier tier) {
        return replacements.computeIfAbsent(new Replacement(override, base, tier.getTier()), key -> {
            final SkillInteractionBinding built = override.replace(base, tier);
            // Its augment said it rewrites this skill, and the stat lookup already applies its numbers to it
            Preconditions.checkState(built != null && built.getSkill() == base.getSkill(),
                    "%s replaced %s with %s", override, base.getSkill().getName(),
                    built == null ? "nothing" : "the behaviour of " + built.getSkill().getName());
            return built;
        });
    }
}
