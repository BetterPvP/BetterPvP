package me.mykindos.betterpvp.core.loot;

import me.mykindos.betterpvp.core.loot.session.LootSession;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("A loot table draws by weight, honours conditions and replacement, and bends weights by pity or progress")
class LootTableWeightingTest {

    private final LootSession session = mock(LootSession.class);
    private final Location location = new Location(mock(World.class), 0, 0, 0);

    @BeforeEach
    void setUp() {
        when(session.getProgress()).thenReturn(new LootProgress());
    }

    @Test
    @DisplayName("without replacement, each entry is drawn at most once, so the bundle stops when the pool runs out")
    void withoutReplacementDrawsEachOnce() {
        final NamedLoot a = new NamedLoot("a");
        final NamedLoot b = new NamedLoot("b");
        final LootTable table = LootTable.builder().id("test")
                .replacementStrategy(ReplacementStrategy.WITHOUT_REPLACEMENT)
                .rollCountFunction(RollCountFunction.constant(5))
                .weightedEntries(new ArrayList<>(List.of(WeightedEntry.of(a, 10), WeightedEntry.of(b, 10))))
                .build();

        final List<Loot<?, ?>> drawn = new ArrayList<>(table.generateLoot(context()).getLoot());

        assertEquals(2, drawn.size());
        assertEquals(new HashSet<>(List.of(a, b)), new HashSet<>(drawn));
    }

    @Test
    @DisplayName("an entry that is one-per-bundle leaves the pool once drawn, even in a table that replaces")
    void oneBundleEntriesLeaveThePool() {
        final NamedLoot unique = new NamedLoot("unique", ReplacementStrategy.WITHOUT_REPLACEMENT, context -> true);
        final NamedLoot never = new NamedLoot("never");
        final LootTable table = LootTable.builder().id("test")
                .rollCountFunction(RollCountFunction.constant(4))
                .weightedEntries(new ArrayList<>(List.of(WeightedEntry.of(unique, 10), WeightedEntry.of(never, 0))))
                .build();

        assertEquals(List.of(unique), new ArrayList<>(table.generateLoot(context()).getLoot()));
    }

    @Test
    @DisplayName("entries whose condition fails are never drawn, and failing guaranteed loot is left out")
    void conditionsAreHonoured() {
        final NamedLoot allowed = new NamedLoot("allowed");
        final NamedLoot blocked = new NamedLoot("blocked", ReplacementStrategy.UNSET, context -> false);
        final NamedLoot bonus = new NamedLoot("bonus");
        final LootTable table = LootTable.builder().id("test")
                .rollCountFunction(RollCountFunction.constant(20))
                .guaranteedLoot(new ArrayList<>(List.of(bonus, blocked)))
                .weightedEntries(new ArrayList<>(List.of(WeightedEntry.of(allowed, 1), WeightedEntry.of(blocked, 1000))))
                .build();

        final List<Loot<?, ?>> drawn = new ArrayList<>(table.generateLoot(context()).getLoot());

        assertEquals(21, drawn.size());
        assertEquals(bonus, drawn.getFirst());
        assertFalse(drawn.contains(blocked));
    }

    @Test
    @DisplayName("pity raises a missing entry's weight after enough bundles without it, and resets once it drops")
    void pityRaisesAMissingEntry() {
        final NamedLoot rare = new NamedLoot("rare");
        final NamedLoot common = new NamedLoot("common");
        final LootTable table = LootTable.builder().id("test")
                .weightDistributionStrategy(WeightDistributionStrategy.PITY)
                .weightedEntries(new ArrayList<>(List.of(WeightedEntry.of(rare, 0), WeightedEntry.of(common, 1))))
                .pityRules(new ArrayList<>(List.of(PityRule.builder().loot(rare).maxAttempts(2)
                        .weightIncrement(100_000_000).build())))
                .build();

        final List<Loot<?, ?>> drawn = new ArrayList<>();
        for (int bundle = 0; bundle < 4; bundle++) {
            drawn.addAll(table.generateLoot(context()).getLoot());
        }

        assertEquals(List.of(common, common, rare, common), drawn);
    }

    @Test
    @DisplayName("progressive weighting pulls weights toward their average, so an unlikely entry becomes as likely")
    void progressiveEvensTheOdds() {
        final NamedLoot rare = new NamedLoot("rare");
        final NamedLoot common = new NamedLoot("common");
        final LootTable table = LootTable.builder().id("test")
                .rollCountFunction(RollCountFunction.constant(1000))
                .weightDistributionStrategy(WeightDistributionStrategy.PROGRESSIVE)
                .progressiveWeightConfig(ProgressiveWeightConfig.builder().maxShift(0).shiftFactor(1)
                        .enableVarianceScaling(false).build())
                .weightedEntries(new ArrayList<>(List.of(WeightedEntry.of(rare, 1), WeightedEntry.of(common, 999))))
                .build();

        final long rares = table.generateLoot(context()).getLoot().stream().filter(rare::equals).count();

        // Evened out, 1,000 draws land outside 350-650 far less than once in a billion runs
        assertTrue(rares > 350 && rares < 650, String.valueOf(rares));
    }

    @Test
    @DisplayName("the preview shows each entry's chance from its default weight, with guaranteed loot at certain")
    void chancesPreviewTheDefaults() {
        final NamedLoot a = new NamedLoot("a");
        final NamedLoot b = new NamedLoot("b");
        final NamedLoot sure = new NamedLoot("sure");
        final LootTable table = LootTable.builder().id("test")
                .guaranteedLoot(new ArrayList<>(List.of(sure)))
                .weightedEntries(new ArrayList<>(List.of(WeightedEntry.of(a, 1), WeightedEntry.of(b, 3))))
                .build();

        assertEquals(Map.of(a, 0.25f, b, 0.75f, sure, 1.0f), table.getChances());
        assertEquals(List.of(b), new ArrayList<>(table.getWeightedLoot().get(3)));

        final LootTable empty = LootTable.builder().id("empty").guaranteedLoot(new ArrayList<>(List.of(sure))).build();
        assertEquals(Map.of(sure, 1.0f), empty.getChances());
        assertEquals(List.of(sure), new ArrayList<>(empty.generateLoot(context()).getLoot()));
    }

    private LootContext context() {
        return new LootContext(session, location, LootSource.of("Test", "test"), Map.of());
    }

    private static final class NamedLoot extends Loot<String, String> {

        private final String name;

        private NamedLoot(String name) {
            this(name, ReplacementStrategy.UNSET, context -> true);
        }

        private NamedLoot(String name, ReplacementStrategy strategy, Predicate<LootContext> condition) {
            super(strategy, condition);
            this.name = name;
        }

        @Override
        public String getReward() {
            return name;
        }

        @Override
        protected String award(LootContext context) {
            return name;
        }

        @Override
        public ItemView getIcon() {
            return ItemView.builder().build();
        }

        @Override
        public String toString() {
            return name;
        }

        // Loot's own equality only compares strategy and condition, as real loot adds its fields to it
        @Override
        public boolean equals(Object other) {
            return other instanceof NamedLoot named && named.name.equals(name);
        }

        @Override
        public int hashCode() {
            return name.hashCode();
        }
    }
}
