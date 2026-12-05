package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * The 3-to-1 Augment Crystal reroll (CLANS-222): three crystals of any augment and tier go in, one comes out.
 * <ul>
 *     <li><b>Upgrade.</b> Three copies of the same augment at the same tier make that augment one tier higher, when
 *     it has one.</li>
 *     <li><b>Reroll.</b> Any other three make a random crystal. Its rarity starts at the <i>floor</i>, the lowest
 *     rarity of the inputs, and climbs one step at a time while a roll succeeds, stopping at the first failure. Each
 *     step succeeds with a small base chance plus a bonus for every input above the floor, capped well below
 *     certain. Within the rolled rarity an augment is picked by its reroll weight and gets the tier of that
 *     rarity.</li>
 * </ul>
 * The result is never below the floor and never Mythical. All odds come from {@code augments.yml}, under
 * {@code reroll}.
 * <p>
 * At the Imbuement Pedestal a reroll is split in two: the pedestal rolls only the rarity ({@link #rollRarity}) and
 * gives the unidentified augment of that rarity, and identifying it picks the augment ({@link #pick}, through
 * {@link UnidentifiedAugments#roll}). {@link #roll} does both at once, with the same odds.
 */
public final class AugmentReroll {

    /** How many crystals go in. */
    public static final int INPUTS = 3;

    private final @NotNull Supplier<? extends Collection<AugmentState>> pool;
    private @NotNull Settings settings = Settings.DEFAULTS;

    /**
     * @param pool the live state of every augment a reroll can give, read on every roll so disabled augments and new
     *             weights count
     */
    public AugmentReroll(@NotNull Supplier<? extends Collection<AugmentState>> pool) {
        this.pool = pool;
    }

    public @NotNull Settings getSettings() {
        return settings;
    }

    public void setSettings(@NotNull Settings settings) {
        this.settings = settings;
    }

    /**
     * Reads the odds from {@code config}, saving the defaults of any that are missing.
     */
    public void load(@NotNull AugmentConfig config) {
        this.settings = Settings.load(config);
    }

    /**
     * @return the lowest rarity of {@code inputs}, which the result never goes below
     */
    public @NotNull ItemRarity floor(@NotNull List<SkillAugmentTier> inputs) {
        Preconditions.checkArgument(!inputs.isEmpty(), "A reroll needs crystals");
        ItemRarity floor = inputs.getFirst().getRarity();
        for (SkillAugmentTier input : inputs) {
            if (input.getRarity().ordinal() < floor.ordinal()) {
                floor = input.getRarity();
            }
        }
        return floor;
    }

    /**
     * @return how many of {@code inputs} are above the floor
     */
    public int inputsAboveFloor(@NotNull List<SkillAugmentTier> inputs) {
        final ItemRarity floor = floor(inputs);
        return (int) inputs.stream().filter(input -> input.getRarity() != floor).count();
    }

    /**
     * @return the chance that each rarity step up succeeds for {@code inputs}
     */
    public double stepChance(@NotNull List<SkillAugmentTier> inputs) {
        final double chance = settings.baseStepChance() + settings.bonusPerInputAboveFloor() * inputsAboveFloor(inputs);
        return Math.max(0.0, Math.min(settings.maxStepChance(), chance));
    }

    /**
     * The guaranteed upgrade of three identical crystals.
     *
     * @return the next tier of the augment, or null if the inputs are not three identical crystals below their top
     * tier, or upgrades are switched off
     */
    public @Nullable Outcome upgrade(@NotNull List<SkillAugmentTier> inputs) {
        if (!settings.upgradeIdentical() || inputs.size() != INPUTS) {
            return null;
        }
        final SkillAugmentTier first = inputs.getFirst();
        for (SkillAugmentTier input : inputs) {
            if (input.getAugment() != first.getAugment() || input.getTier() != first.getTier()) {
                return null;
            }
        }
        if (first.getTier() >= first.getAugment().getTiers() || !obtainable(first.getAugment())) {
            return null;
        }
        return new Outcome(first.getAugment(), first.getTier() + 1, 0);
    }

    /**
     * The rarities a random reroll of {@code inputs} can land on, lowest first: every rarity from the floor up to
     * Legendary that some augment can give, at most {@link Settings#maxSteps()} steps above the first.
     */
    public @NotNull List<ItemRarity> ladder(@NotNull List<SkillAugmentTier> inputs) {
        final ItemRarity floor = floor(inputs);
        final List<ItemRarity> ladder = new ArrayList<>();
        for (int i = floor.ordinal(); i <= ItemRarity.LEGENDARY.ordinal(); i++) {
            final ItemRarity rarity = ItemRarity.values()[i];
            if (!candidates(rarity).isEmpty()) {
                ladder.add(rarity);
            }
            if (ladder.size() > settings.maxSteps()) {
                break;
            }
        }
        return ladder;
    }

    /**
     * @return whether {@code inputs} make a reroll: three crystals that upgrade, or that some augment can be rolled
     * from
     */
    public boolean accepts(@NotNull List<SkillAugmentTier> inputs) {
        return inputs.size() == INPUTS && (upgrade(inputs) != null || !ladder(inputs).isEmpty());
    }

    /**
     * The chance of each rarity a random reroll of {@code inputs} can give, lowest first. They add up to 1.
     */
    public @NotNull Map<ItemRarity, Double> odds(@NotNull List<SkillAugmentTier> inputs) {
        final List<ItemRarity> ladder = ladder(inputs);
        final double step = stepChance(inputs);
        final Map<ItemRarity, Double> odds = new LinkedHashMap<>();
        double reach = 1.0;
        for (int i = 0; i < ladder.size(); i++) {
            final boolean top = i == ladder.size() - 1;
            odds.put(ladder.get(i), top ? reach : reach * (1.0 - step));
            reach *= step;
        }
        return odds;
    }

    /**
     * Rolls the crystal {@code inputs} make: the upgrade, or a rolled rarity and then an augment picked within it.
     * The pedestal does the second half later, when the unidentified augment it gives is identified.
     *
     * @throws IllegalArgumentException if they make no reroll
     */
    public @NotNull Outcome roll(@NotNull List<SkillAugmentTier> inputs, @NotNull RandomGenerator random) {
        Preconditions.checkArgument(inputs.size() == INPUTS, "A reroll takes %s crystals", INPUTS);
        final Outcome upgrade = upgrade(inputs);
        if (upgrade != null) {
            return upgrade;
        }
        return pick(rollRarity(inputs, random), random);
    }

    /**
     * Rolls only the rarity of a random reroll of {@code inputs}: the floor, stepped up while each roll succeeds.
     */
    public @NotNull ItemRarity rollRarity(@NotNull List<SkillAugmentTier> inputs, @NotNull RandomGenerator random) {
        final List<ItemRarity> ladder = ladder(inputs);
        Preconditions.checkArgument(!ladder.isEmpty(), "No augment can be rolled at or above %s", floor(inputs));
        final double step = stepChance(inputs);
        int index = 0;
        while (index < ladder.size() - 1 && random.nextDouble() < step) {
            index++;
        }
        return ladder.get(index);
    }

    /**
     * Picks an augment that has a tier of {@code rarity}, by reroll weight.
     */
    public @NotNull Outcome pick(@NotNull ItemRarity rarity, @NotNull RandomGenerator random) {
        final List<Outcome> candidates = candidates(rarity);
        Preconditions.checkArgument(!candidates.isEmpty(), "No augment has a %s tier", rarity);
        long total = 0;
        for (Outcome candidate : candidates) {
            total += candidate.rerollWeight();
        }
        long roll = random.nextLong(total);
        for (Outcome candidate : candidates) {
            roll -= candidate.rerollWeight();
            if (roll < 0) {
                return candidate;
            }
        }
        return candidates.getLast();
    }

    /**
     * @return every obtainable augment (enabled and implemented) with a positive reroll weight and a tier of
     * {@code rarity}, at that tier. Mythical has candidates too, for identifying a Mythical unidentified augment;
     * the reroll itself never reaches it, since {@link #ladder} stops at Legendary.
     */
    public @NotNull List<Outcome> candidates(@NotNull ItemRarity rarity) {
        final List<Outcome> candidates = new ArrayList<>();
        for (AugmentState state : pool.get()) {
            if (!state.obtainable() || state.rerollWeight() <= 0) {
                continue;
            }
            final SkillAugment augment = state.augment();
            final int tier = rarity.ordinal() - augment.getBaseRarity().ordinal() + 1;
            if (tier >= 1 && tier <= augment.getTiers()) {
                candidates.add(new Outcome(augment, tier, state.rerollWeight()));
            }
        }
        return candidates;
    }

    private boolean obtainable(@NotNull SkillAugment augment) {
        for (AugmentState state : pool.get()) {
            if (state.augment().getId().equals(augment.getId())) {
                return state.obtainable();
            }
        }
        return false;
    }

    /**
     * The crystal a reroll gives.
     *
     * @param rerollWeight the augment's live reroll weight, which it was picked by; 0 for a guaranteed upgrade,
     *                     which isn't picked
     */
    public record Outcome(@NotNull SkillAugment augment, int tier, int rerollWeight) {

        public @NotNull ItemRarity rarity() {
            return augment.rarity(tier);
        }
    }

    /**
     * The tunable odds of the reroll.
     *
     * @param baseStepChance          the chance of each rarity step up
     * @param bonusPerInputAboveFloor added to that chance for each input above the floor
     * @param maxStepChance           the most a step's chance can reach, below 1 so nothing guarantees an upgrade
     * @param maxSteps                how many steps above the floor a reroll can climb
     * @param upgradeIdentical        whether three identical crystals make the next tier instead of a random one
     */
    public record Settings(double baseStepChance, double bonusPerInputAboveFloor, double maxStepChance, int maxSteps,
                           boolean upgradeIdentical) {

        public static final Settings DEFAULTS = new Settings(0.08, 0.04, 0.5, 4, true);

        public Settings {
            Preconditions.checkArgument(maxStepChance < 1.0, "A rarity step must never be certain");
            Preconditions.checkArgument(maxSteps >= 0, "maxSteps can't be negative");
        }

        static @NotNull Settings load(@NotNull AugmentConfig config) {
            return new Settings(
                    config.get("reroll.base-step-chance", DEFAULTS.baseStepChance(), Number.class).doubleValue(),
                    config.get("reroll.bonus-per-input-above-floor", DEFAULTS.bonusPerInputAboveFloor(),
                            Number.class).doubleValue(),
                    Math.min(0.99, config.get("reroll.max-step-chance", DEFAULTS.maxStepChance(), Number.class)
                            .doubleValue()),
                    Math.max(0, config.get("reroll.max-steps", DEFAULTS.maxSteps(), Number.class).intValue()),
                    config.get("reroll.upgrade-identical", DEFAULTS.upgradeIdentical(), Boolean.class));
        }
    }
}
