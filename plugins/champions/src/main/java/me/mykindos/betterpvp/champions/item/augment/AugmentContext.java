package me.mykindos.betterpvp.champions.item.augment;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The augments that apply to one skill of one player right now, from {@link AugmentResolver#getAugments}: the
 * crystals socketed where that skill reads them (the held weapon for an active skill, all worn armour for a passive)
 * whose augment affects the skill. Copies of the same augment at the same tier are merged into one
 * {@link ActiveAugment} with a count.
 * <p>
 * The helpers follow the stacking rules of {@code docs/SKILL_AUGMENTS.md}: increases add up before they multiply
 * once, reductions multiply copy by copy. Augments are listed in the order they were found: the main hand, then
 * helmet, chestplate, leggings and boots, each item's sockets in order. That order is the last tie-break between
 * armour overrides (CLANS-219).
 *
 * @param augments the active augments, merged per augment and tier
 */
public record AugmentContext(@NotNull List<ActiveAugment> augments) {

    /** No augment applies. */
    public static final AugmentContext EMPTY = new AugmentContext(List.of());

    public AugmentContext {
        augments = List.copyOf(augments);
    }

    /**
     * One augment at one tier, socketed {@code copies} times where the skill reads it.
     *
     * @param tier   the socketed tier
     * @param copies how many copies of that tier apply, at least 1
     */
    public record ActiveAugment(@NotNull SkillAugmentTier tier, int copies) {

        public @NotNull SkillAugment augment() {
            return tier.getAugment();
        }

        /**
         * @return whether this augment has a value named {@code valueName}
         */
        public boolean hasValue(@NotNull String valueName) {
            return augment().getValues().stream().anyMatch(value -> value.name().equals(valueName));
        }

        /**
         * @return the value named {@code valueName} at this tier, for one copy
         */
        public double value(@NotNull String valueName) {
            return augment().value(valueName, tier.getTier());
        }
    }

    /**
     * Merges socketed tiers into a context: copies of the same tier become one entry, first-seen order kept.
     *
     * @param socketed every applying tier, one entry per socketed crystal
     */
    public static @NotNull AugmentContext of(@NotNull List<SkillAugmentTier> socketed) {
        if (socketed.isEmpty()) {
            return EMPTY;
        }
        final Map<SkillAugmentTier, Integer> copies = new LinkedHashMap<>();
        for (SkillAugmentTier tier : socketed) {
            copies.merge(tier, 1, Integer::sum);
        }
        final List<ActiveAugment> merged = new ArrayList<>(copies.size());
        copies.forEach((tier, count) -> merged.add(new ActiveAugment(tier, count)));
        return new AugmentContext(merged);
    }

    /**
     * @return whether no augment applies
     */
    public boolean isEmpty() {
        return augments.isEmpty();
    }

    /**
     * @return the active augments of {@code kind}
     */
    public @NotNull List<ActiveAugment> ofKind(@NotNull AugmentKind kind) {
        return augments.stream().filter(active -> active.augment().getKind() == kind).toList();
    }

    /**
     * @return how many copies of {@code augment} apply, over all its tiers
     */
    public int copies(@NotNull SkillAugment augment) {
        int total = 0;
        for (ActiveAugment active : augments) {
            if (active.augment() == augment) {
                total += active.copies();
            }
        }
        return total;
    }

    /**
     * @param augmentId an augment id, such as {@code swiftness}
     * @return whether any copy of that augment applies
     */
    public boolean has(@NotNull String augmentId) {
        final String id = SkillAugment.normaliseId(augmentId);
        return augments.stream().anyMatch(active -> active.augment().getId().equals(id));
    }

    /**
     * @return the value named {@code valueName} added up over every copy of every augment that has it, 0 if none does;
     * for example the bonus levels of level augments, or the summed percentage of an increase
     */
    public double sum(@NotNull String valueName) {
        double total = 0;
        for (ActiveAugment active : augments) {
            if (active.hasValue(valueName)) {
                total += active.value(valueName) * active.copies();
            }
        }
        return total;
    }

    /**
     * @return {@code 1 + Σ value}: the multiplier of an increase such as {@code damage-increase}, 1 if none applies
     */
    public double increaseMultiplier(@NotNull String valueName) {
        return 1 + sum(valueName);
    }

    /**
     * @return {@code Π (1 − value)} over every copy: the multiplier of a reduction such as {@code cooldown-reduction},
     * 1 if none applies
     */
    public double reductionMultiplier(@NotNull String valueName) {
        double multiplier = 1;
        for (ActiveAugment active : augments) {
            if (active.hasValue(valueName)) {
                multiplier *= Math.pow(1 - active.value(valueName), active.copies());
            }
        }
        return multiplier;
    }

    /**
     * @return the bonus levels of every applying {@link AugmentKind#LEVEL level augment}, rounded down
     */
    public int bonusLevels() {
        double total = 0;
        for (ActiveAugment active : ofKind(AugmentKind.LEVEL)) {
            if (active.hasValue("levels")) {
                total += active.value("levels") * active.copies();
            }
        }
        return (int) Math.floor(total);
    }

    /**
     * @return the applying behaviour overrides, generic and skill-specific, in the order they were found; picking the
     * one that wins is the override framework's job (CLANS-219)
     */
    public @NotNull List<ActiveAugment> overrides() {
        return augments.stream().filter(active -> active.augment().getKind().isOverride()).toList();
    }
}
