package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The odds of the 3-to-1 Augment Crystal reroll (CLANS-222), on the launch catalogue: the rarity floor always holds,
 * and simulated rerolls land on each rarity, and each augment within it, as often as the configured odds say.
 */
@DisplayName("The 3-to-1 Augment Crystal reroll")
class AugmentRerollTest {

    private static final int ROLLS = 200_000;

    private static final AugmentItemTypes NO_ITEMS = new AugmentItemTypes() {
        @Override
        public @Nullable SkillType weaponType(@NotNull Item item) {
            return null;
        }

        @Override
        public boolean isArmor(@NotNull Item item) {
            return false;
        }

        @Override
        public @Nullable Role armorRole(@NotNull Item item) {
            return null;
        }
    };

    private Map<String, SkillAugment> catalogue;
    private Map<String, AugmentState> states;
    private AugmentReroll reroll;

    @BeforeEach
    void setUp() {
        catalogue = new HashMap<>();
        states = new HashMap<>();
        for (SkillAugment augment : AugmentCatalogue.all()) {
            catalogue.put(augment.getId(), augment);
            states.put(augment.getId(), AugmentState.defaults(augment));
        }
        reroll = new AugmentReroll(states::values);
    }

    @Test
    @DisplayName("three Commons have the odds the ticket proposes: about 92% Common, 7% Uncommon and under 1% Rare")
    void threeCommonsMatchTheProposedOdds() {
        final List<SkillAugmentTier> inputs = List.of(tier("swiftness", 1), tier("efficiency", 1),
                tier("persistence", 1));
        final Map<ItemRarity, Double> odds = reroll.odds(inputs);

        assertEquals(ItemRarity.COMMON, reroll.floor(inputs));
        assertEquals(0.08, reroll.stepChance(inputs), 1e-9);
        assertEquals(0.92, odds.get(ItemRarity.COMMON), 1e-9);
        assertEquals(0.08 * 0.92, odds.get(ItemRarity.UNCOMMON), 1e-9);
        assertTrue(odds.get(ItemRarity.RARE) < 0.01);
        assertEquals(1.0, odds.values().stream().mapToDouble(Double::doubleValue).sum(), 1e-9);
        assertFalse(odds.containsKey(ItemRarity.MYTHICAL));
    }

    @Test
    @DisplayName("each input above the floor adds the configured bonus to every step, capped below certain")
    void inputsAboveTheFloorImproveTheOdds() {
        final List<SkillAugmentTier> oneAbove = List.of(tier("swiftness", 1), tier("swiftness", 2),
                tier("efficiency", 1));
        final List<SkillAugmentTier> twoAbove = List.of(tier("swiftness", 1), tier("pierce", 1), tier("chain", 1));

        assertEquals(1, reroll.inputsAboveFloor(oneAbove));
        assertEquals(0.12, reroll.stepChance(oneAbove), 1e-9);
        assertEquals(0.16, reroll.stepChance(twoAbove), 1e-9);

        reroll.setSettings(new AugmentReroll.Settings(0.08, 0.4, 0.5, 4, true));
        assertEquals(0.5, reroll.stepChance(twoAbove), 1e-9, "the cap keeps an upgrade from being certain");
    }

    @Test
    @DisplayName("simulated rerolls never go below the floor and match the configured rarity odds")
    void simulatedRarityDistributionMatchesTheOdds() {
        final List<List<SkillAugmentTier>> inputSets = List.of(
                List.of(tier("swiftness", 1), tier("efficiency", 1), tier("persistence", 1)),
                List.of(tier("swiftness", 1), tier("pierce", 1), tier("chain", 1)),
                List.of(tier("potency", 3), tier("echo", 1), tier("ambush", 1)),
                List.of(tier("shadowstep", 1), tier("meteor", 1), tier("multishot", 1)),
                List.of(tier("passive-mastery", 1), tier("shadowstep", 1), tier("maelstrom", 1)));
        reroll.setSettings(new AugmentReroll.Settings(0.25, 0.1, 0.5, 4, true));

        final SplittableRandom random = new SplittableRandom(222);
        for (List<SkillAugmentTier> inputs : inputSets) {
            final ItemRarity floor = reroll.floor(inputs);
            final Map<ItemRarity, Double> odds = reroll.odds(inputs);
            final Map<ItemRarity, Integer> seen = new EnumMap<>(ItemRarity.class);
            for (int i = 0; i < ROLLS; i++) {
                final AugmentReroll.Outcome outcome = reroll.roll(inputs, random);
                assertTrue(outcome.rarity().isAtLeast(floor), outcome + " fell below the floor " + floor);
                assertTrue(outcome.rarity().ordinal() <= ItemRarity.LEGENDARY.ordinal(), "never Mythical");
                seen.merge(outcome.rarity(), 1, Integer::sum);
            }
            for (ItemRarity rarity : ItemRarity.values()) {
                final double expected = odds.getOrDefault(rarity, 0.0);
                final double observed = seen.getOrDefault(rarity, 0) / (double) ROLLS;
                assertWithinSampling(expected, observed, inputs + " -> " + rarity);
            }
        }
    }

    @Test
    @DisplayName("for every combination of three crystals, the odds, the luckiest and unluckiest rolls and a random roll never go below the floor")
    void floorHoldsForEveryInputCombination() {
        final List<SkillAugmentTier> all = new ArrayList<>();
        for (SkillAugment augment : catalogue.values()) {
            for (int tier = 1; tier <= augment.getTiers(); tier++) {
                all.add(tier(augment.getId(), tier));
            }
        }
        final RandomGenerator alwaysStep = () -> 0L;
        final RandomGenerator neverStep = () -> -1L;
        final SplittableRandom random = new SplittableRandom(224);

        for (AugmentReroll.Settings settings : List.of(AugmentReroll.Settings.DEFAULTS,
                new AugmentReroll.Settings(0.25, 0.1, 0.5, 4, true),
                new AugmentReroll.Settings(0.5, 0.2, 0.5, 1, false))) {
            reroll.setSettings(settings);
            int accepted = 0;
            for (int a = 0; a < all.size(); a++) {
                for (int b = a; b < all.size(); b++) {
                    for (int c = b; c < all.size(); c++) {
                        final List<SkillAugmentTier> inputs = List.of(all.get(a), all.get(b), all.get(c));
                        if (!reroll.accepts(inputs)) {
                            continue;
                        }
                        accepted++;
                        final ItemRarity floor = reroll.floor(inputs);
                        final String what = inputs + " with " + settings;

                        assertTrue(floor.isAtLeast(lowest(inputs)) && lowest(inputs).isAtLeast(floor), what);
                        assertTrue(reroll.roll(inputs, random).rarity().isAtLeast(floor), what);
                        if (reroll.upgrade(inputs) != null) {
                            continue;
                        }
                        final Map<ItemRarity, Double> odds = reroll.odds(inputs);
                        assertTrue(odds.keySet().stream().allMatch(rarity -> rarity.isAtLeast(floor)), what);
                        assertFalse(odds.containsKey(ItemRarity.MYTHICAL), what);
                        assertEquals(1.0, odds.values().stream().mapToDouble(Double::doubleValue).sum(), 1e-9, what);
                        assertTrue(reroll.rollRarity(inputs, neverStep).isAtLeast(floor), what);
                        assertTrue(reroll.rollRarity(inputs, alwaysStep).isAtLeast(floor), what);
                        final List<ItemRarity> ladder = reroll.ladder(inputs);
                        assertEquals(ladder.getLast(), reroll.rollRarity(inputs, alwaysStep), what);
                        assertTrue(ladder.size() <= settings.maxSteps() + 1, what);
                    }
                }
            }
            assertTrue(accepted > 1000, "most combinations reroll, " + accepted + " did");
        }
    }

    private static ItemRarity lowest(List<SkillAugmentTier> inputs) {
        return inputs.stream().map(SkillAugmentTier::getRarity)
                .min(java.util.Comparator.comparingInt(Enum::ordinal)).orElseThrow();
    }

    @Test
    @DisplayName("three Legendaries give a Legendary, never an Epic")
    void threeLegendariesStayLegendary() {
        final List<SkillAugmentTier> inputs = List.of(tier("shadowstep", 1), tier("meteor", 1),
                tier("cluster-bomb", 1));
        final SplittableRandom random = new SplittableRandom(7);
        for (int i = 0; i < 20_000; i++) {
            assertEquals(ItemRarity.LEGENDARY, reroll.roll(inputs, random).rarity());
        }
        assertEquals(Map.of(ItemRarity.LEGENDARY, 1.0), reroll.odds(inputs));
    }

    @Test
    @DisplayName("within a rarity, the augment is picked by its reroll weight")
    void augmentsArePickedByRerollWeight() {
        final ItemRarity rarity = ItemRarity.LEGENDARY;
        final List<AugmentReroll.Outcome> candidates = reroll.candidates(rarity);
        final long total = candidates.stream().mapToLong(AugmentReroll.Outcome::rerollWeight).sum();

        final SplittableRandom random = new SplittableRandom(19);
        final Map<String, Integer> seen = new HashMap<>();
        for (int i = 0; i < ROLLS; i++) {
            final AugmentReroll.Outcome outcome = reroll.pick(rarity, random);
            assertEquals(rarity, outcome.rarity());
            seen.merge(outcome.augment().getId(), 1, Integer::sum);
        }
        for (AugmentReroll.Outcome candidate : candidates) {
            final double expected = candidate.rerollWeight() / (double) total;
            final double observed = seen.getOrDefault(candidate.augment().getId(), 0) / (double) ROLLS;
            assertWithinSampling(expected, observed, candidate.augment().getId());
        }
        // Both weapon and armour augments are in the pool
        assertTrue(candidates.stream().anyMatch(c -> c.augment().slots().contains(AugmentSlot.WEAPON)));
        assertTrue(reroll.candidates(ItemRarity.EPIC).stream()
                .anyMatch(c -> c.augment().slots().contains(AugmentSlot.ARMOR)));
    }

    @Test
    @DisplayName("rolling the rarity first and picking the augment later, as the pedestal and identifying do, gives each crystal the odds of a whole reroll")
    void splitRerollKeepsTheOdds() {
        final List<SkillAugmentTier> inputs = List.of(tier("swiftness", 2), tier("pierce", 1), tier("meteor", 1));
        reroll.setSettings(new AugmentReroll.Settings(0.25, 0.1, 0.5, 4, true));
        final Map<ItemRarity, Double> odds = reroll.odds(inputs);

        final SplittableRandom random = new SplittableRandom(302);
        final Map<AugmentReroll.Outcome, Integer> seen = new HashMap<>();
        for (int i = 0; i < ROLLS; i++) {
            // The pedestal rolls the rarity and gives that unidentified augment; identifying it picks the augment
            final ItemRarity rarity = reroll.rollRarity(inputs, random);
            seen.merge(reroll.pick(rarity, random), 1, Integer::sum);
        }
        for (Map.Entry<ItemRarity, Double> entry : odds.entrySet()) {
            final List<AugmentReroll.Outcome> candidates = reroll.candidates(entry.getKey());
            final long total = candidates.stream().mapToLong(AugmentReroll.Outcome::rerollWeight).sum();
            for (AugmentReroll.Outcome candidate : candidates) {
                final double expected = entry.getValue() * candidate.rerollWeight() / total;
                final double observed = seen.getOrDefault(candidate, 0) / (double) ROLLS;
                assertWithinSampling(expected, observed, candidate.toString());
            }
        }
    }

    @Test
    @DisplayName("three identical crystals upgrade to the next tier, and roll at random from their top tier")
    void identicalCrystalsUpgrade() {
        final List<SkillAugmentTier> swiftnessOne = List.of(tier("swiftness", 1), tier("swiftness", 1),
                tier("swiftness", 1));
        final AugmentReroll.Outcome upgrade = reroll.roll(swiftnessOne, new SplittableRandom(1));
        assertEquals(catalogue.get("swiftness"), upgrade.augment());
        assertEquals(2, upgrade.tier());

        final List<SkillAugmentTier> swiftnessTop = List.of(tier("swiftness", 4), tier("swiftness", 4),
                tier("swiftness", 4));
        assertNull(reroll.upgrade(swiftnessTop));
        assertTrue(reroll.accepts(swiftnessTop));
        assertTrue(reroll.roll(swiftnessTop, new SplittableRandom(2)).rarity().isAtLeast(ItemRarity.EPIC));

        reroll.setSettings(new AugmentReroll.Settings(0.08, 0.04, 0.5, 4, false));
        assertNull(reroll.upgrade(swiftnessOne), "upgrades can be switched off");
    }

    @Test
    @DisplayName("max steps limits how far a reroll can climb, and disabled augments never come out")
    void maxStepsAndDisabledAugments() {
        final List<SkillAugmentTier> commons = List.of(tier("swiftness", 1), tier("efficiency", 1),
                tier("expanse", 1));
        reroll.setSettings(new AugmentReroll.Settings(0.4, 0.0, 0.5, 1, true));
        assertEquals(List.of(ItemRarity.COMMON, ItemRarity.UNCOMMON), reroll.ladder(commons));

        reroll.setSettings(AugmentReroll.Settings.DEFAULTS);
        final ExtendedYamlConfiguration disabled = new ExtendedYamlConfiguration();
        disabled.set("swiftness.enabled", false);
        states.put("swiftness", AugmentState.read(catalogue.get("swiftness"), disabled, true, path -> {
        }));
        assertTrue(reroll.candidates(ItemRarity.COMMON).stream()
                .noneMatch(c -> c.augment().getId().equals("swiftness")));
    }

    @Test
    @DisplayName("the odds are read from config under reroll, saving the ticket's defaults")
    void settingsLoadFromConfig() {
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();
        assertEquals(AugmentReroll.Settings.DEFAULTS, AugmentReroll.Settings.read(file));
        assertEquals(0.08, file.get("reroll.base-step-chance"));
        assertEquals(0.04, file.get("reroll.bonus-per-input-above-floor"));
        assertEquals(0.5, file.get("reroll.max-step-chance"));
        assertEquals(4, file.get("reroll.max-steps"));
        assertEquals(true, file.get("reroll.upgrade-identical"));

        file.set("reroll.max-steps", 2);
        file.set("reroll.base-step-chance", 0.1);
        assertEquals(new AugmentReroll.Settings(0.1, 0.04, 0.5, 2, true), AugmentReroll.Settings.read(file));
        assertEquals("<0.1%", AugmentRerollImbuementRecipe.percent(0.0005));
        assertEquals("92.0%", AugmentRerollImbuementRecipe.percent(0.92));
    }

    /** Within five standard errors of a binomial proportion, plus a little slack for proportions near 0. */
    private static void assertWithinSampling(double expected, double observed, String what) {
        final double tolerance = 5 * Math.sqrt(expected * (1 - expected) / ROLLS) + 1e-4;
        assertEquals(expected, observed, tolerance, what);
    }

    private SkillAugmentTier tier(String id, int tier) {
        return new SkillAugmentTier(catalogue.get(id), tier, NO_ITEMS);
    }
}
