package me.mykindos.betterpvp.core.item.purity.distribution;

import com.google.gson.JsonParser;
import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import me.mykindos.betterpvp.core.item.purity.loader.DatabasePurityDistributionLoader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Purity rolls follow a weighted distribution")
class PurityDistributionRegistryTest {

    private final DatabasePurityDistributionLoader loader = mock(DatabasePurityDistributionLoader.class);

    @Test
    @DisplayName("a roll only lands on purities with weight, and an empty distribution rolls Moderate")
    void rollsLandOnWeightedPurities() {
        final PurityDistribution split = new PurityDistribution("split",
                Map.of(ItemPurity.PITIFUL, 1, ItemPurity.PERFECT, 1, ItemPurity.MODERATE, 0));
        final Set<ItemPurity> seen = EnumSet.noneOf(ItemPurity.class);
        for (int i = 0; i < 500; i++) {
            seen.add(split.roll());
        }

        assertEquals(EnumSet.of(ItemPurity.PITIFUL, ItemPurity.PERFECT), seen);
        assertEquals(2, split.getTotalWeight());
        assertEquals(0, split.getWeight(ItemPurity.POLISHED));
        assertEquals(ItemPurity.MODERATE, new PurityDistribution("empty", Map.of()).roll());
    }

    @Test
    @DisplayName("with nothing published, every name falls back to the built-in curve")
    void nothingPublishedFallsBack() {
        when(loader.loadDistributions()).thenReturn(Map.of());

        final PurityDistributionRegistry registry = new PurityDistributionRegistry(loader);

        final PurityDistribution fallback = registry.getDefaultDistribution();
        assertEquals("fallback", fallback.getName());
        assertEquals(100, fallback.getTotalWeight());
        assertEquals(2, fallback.getWeight(ItemPurity.PERFECT));
        assertSame(fallback, registry.getDistribution("legendary"));
        assertEquals(Map.of(), registry.getAllDistributions());
    }

    @Test
    @DisplayName("a published default replaces the fallback, and named ones are found by name after a reload")
    void publishedDistributionsAreUsed() {
        final PurityDistribution standard = new PurityDistribution("default", Map.of(ItemPurity.MODERATE, 1));
        final PurityDistribution boss = new PurityDistribution("boss", Map.of(ItemPurity.PERFECT, 1));
        when(loader.loadDistributions()).thenReturn(Map.of()).thenReturn(Map.of("default", standard, "boss", boss));
        final PurityDistributionRegistry registry = new PurityDistributionRegistry(loader);

        registry.reload();

        assertSame(standard, registry.getDefaultDistribution());
        assertSame(boss, registry.getDistribution("boss"));
        assertSame(standard, registry.getDistribution("missing"));
        assertEquals(2, registry.getAllDistributions().size());
    }

    @Test
    @DisplayName("a published row is read by its weights, skipping purity names that don't exist")
    void rowsAreReadSkippingUnknownPurities() {
        final PurityDistribution read = new PurityDistributionDeserializer().deserialize(JsonParser.parseString(
                "{\"distribution_name\":\"boss\",\"weights\":{\"PERFECT\":3,\"GODLY\":9,\"PRISTINE\":1}}"), null, null);

        assertEquals("boss", read.getName());
        assertEquals(Map.of(ItemPurity.PERFECT, 3, ItemPurity.PRISTINE, 1), read.getWeights());
    }
}
