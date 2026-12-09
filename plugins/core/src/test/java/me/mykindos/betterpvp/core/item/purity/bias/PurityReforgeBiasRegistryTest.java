package me.mykindos.betterpvp.core.item.purity.bias;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import me.mykindos.betterpvp.core.item.purity.loader.DatabasePurityReforgeBiasLoader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Reforging leans toward low or high stats by purity")
class PurityReforgeBiasRegistryTest {

    private final DatabasePurityReforgeBiasLoader loader = mock(DatabasePurityReforgeBiasLoader.class);

    @Test
    @DisplayName("a biased ratio stays between 0 and 1 and averages near alpha over alpha plus beta")
    void ratiosAverageNearTheMean() {
        final PurityReforgeBias low = new PurityReforgeBias(ItemPurity.PITIFUL, 0.3, 3.0);
        final PurityReforgeBias high = new PurityReforgeBias(ItemPurity.PERFECT, 3.0, 0.3);

        assertTrue(mean(low) < 0.2, "low mean " + mean(low));
        assertTrue(mean(high) > 0.8, "high mean " + mean(high));
    }

    @Test
    @DisplayName("a bias needs positive parameters and a purity, and equals another with the same three")
    void biasesAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> new PurityReforgeBias(ItemPurity.FRAGILE, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new PurityReforgeBias(ItemPurity.FRAGILE, 1, -1));
        assertThrows(NullPointerException.class, () -> new PurityReforgeBias(null, 1, 1));
        final PurityReforgeBias bias = new PurityReforgeBias(ItemPurity.FRAGILE, 1, 2);
        assertEquals(new PurityReforgeBias(ItemPurity.FRAGILE, 1, 2), bias);
        assertEquals(new PurityReforgeBias(ItemPurity.FRAGILE, 1, 2).hashCode(), bias.hashCode());
        assertNotEquals(new PurityReforgeBias(ItemPurity.MODERATE, 1, 2), bias);
        assertTrue(bias.toString().contains("mean=0.33"), bias.toString());
    }

    @Test
    @DisplayName("every purity has a bias: the published ones, and built-in ones for the rest")
    void everyPurityHasABias() {
        final PurityReforgeBias published = new PurityReforgeBias(ItemPurity.PERFECT, 9, 1);
        when(loader.loadBiases()).thenReturn(Map.of()).thenReturn(Map.of(ItemPurity.PERFECT, published));
        final PurityReforgeBiasRegistry registry = new PurityReforgeBiasRegistry(loader);
        // Its feature reloads it once as it enables
        registry.reload();

        assertEquals(ItemPurity.values().length, registry.getAllBiases().size());
        assertEquals(new PurityReforgeBias(ItemPurity.PERFECT, 2.5, 0.5), registry.getBias(ItemPurity.PERFECT));
        assertEquals(new PurityReforgeBias(ItemPurity.PITIFUL, 0.3, 3.0), registry.getBias(ItemPurity.PITIFUL));

        registry.reload();
        assertSame(published, registry.getBias(ItemPurity.PERFECT));
        assertEquals(new PurityReforgeBias(ItemPurity.MODERATE, 1.0, 1.5), registry.getBias(ItemPurity.MODERATE));
    }

    @Test
    @DisplayName("a published row needs a real purity and positive parameters")
    void rowsAreValidated() {
        final PurityReforgeBiasDeserializer reader = new PurityReforgeBiasDeserializer();

        assertEquals(new PurityReforgeBias(ItemPurity.POLISHED, 1.6, 1.2), reader.deserialize(JsonParser.parseString(
                "{\"purity\":\"POLISHED\",\"alpha\":1.6,\"beta\":1.2,\"notes\":\"\"}"), null, null));
        assertThrows(JsonParseException.class, () -> reader.deserialize(JsonParser.parseString(
                "{\"purity\":\"GODLY\",\"alpha\":1,\"beta\":1}"), null, null));
        assertThrows(JsonParseException.class, () -> reader.deserialize(JsonParser.parseString(
                "{\"purity\":\"POLISHED\",\"alpha\":0,\"beta\":1}"), null, null));
    }

    private static double mean(PurityReforgeBias bias) {
        double total = 0;
        for (int i = 0; i < 2_000; i++) {
            final double ratio = bias.generateBiasedRatio();
            assertTrue(ratio >= 0 && ratio <= 1, "ratio " + ratio);
            total += ratio;
        }
        return total / 2_000;
    }
}
