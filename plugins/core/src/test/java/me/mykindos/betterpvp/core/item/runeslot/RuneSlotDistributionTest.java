package me.mykindos.betterpvp.core.item.runeslot;

import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Rune slots roll sockets, then a maximum no lower than them")
class RuneSlotDistributionTest {

    @Test
    @DisplayName("the maximum never falls below the sockets rolled")
    void theMaximumIsAtLeastTheSockets() {
        final RuneSlotDistribution distribution = new RuneSlotDistribution(ItemPurity.MODERATE,
                Map.of(1, 1, 3, 1), Map.of(0, 5, 2, 5, 4, 5));
        final Set<String> seen = new HashSet<>();

        for (int i = 0; i < 400; i++) {
            final RuneSlotDistribution.RuneSlotRoll roll = distribution.roll();
            assertTrue(roll.getMaxSockets() >= roll.getSockets(), roll.toString());
            seen.add(roll.toString());
        }

        assertEquals(Set.of("1/2", "1/4", "3/4"), seen);
    }

    @Test
    @DisplayName("with no maximum high enough, the maximum is the sockets themselves")
    void noHighEnoughMaximumKeepsTheSockets() {
        final RuneSlotDistribution distribution = new RuneSlotDistribution(ItemPurity.PERFECT,
                Map.of(4, 1), Map.of(0, 1, 2, 3));

        assertEquals("4/4", distribution.roll().toString());
    }

    @Test
    @DisplayName("all-zero weights fall back to the lowest key")
    void zeroWeightsFallBackToTheLowestKey() {
        final RuneSlotDistribution distribution = new RuneSlotDistribution(ItemPurity.PITIFUL,
                Map.of(2, 0, 1, 0), Map.of(3, 0, 4, 0));

        assertEquals("1/3", distribution.roll().toString());
    }

    @Test
    @DisplayName("weights need keys 0 to 4, no negatives and at least one entry")
    void weightsAreValidated() {
        assertThrows(IllegalArgumentException.class,
                () -> new RuneSlotDistribution(ItemPurity.FRAGILE, Map.of(), Map.of(0, 1)));
        assertThrows(IllegalArgumentException.class,
                () -> new RuneSlotDistribution(ItemPurity.FRAGILE, Map.of(5, 1), Map.of(0, 1)));
        assertThrows(IllegalArgumentException.class,
                () -> new RuneSlotDistribution(ItemPurity.FRAGILE, Map.of(0, 1), Map.of(-1, 1)));
        assertThrows(IllegalArgumentException.class,
                () -> new RuneSlotDistribution(ItemPurity.FRAGILE, Map.of(0, -2), Map.of(0, 1)));
        assertThrows(NullPointerException.class,
                () -> new RuneSlotDistribution(null, Map.of(0, 1), Map.of(0, 1)));
        assertThrows(IllegalArgumentException.class, () -> new RuneSlotDistribution.RuneSlotRoll(3, 2));
    }

    @Test
    @DisplayName("two distributions with the same purity and weights are equal")
    void equalByPurityAndWeights() {
        final RuneSlotDistribution one = new RuneSlotDistribution(ItemPurity.FRAGILE, Map.of(0, 1), Map.of(1, 2));

        assertEquals(new RuneSlotDistribution(ItemPurity.FRAGILE, Map.of(0, 1), Map.of(1, 2)), one);
        assertEquals(new RuneSlotDistribution(ItemPurity.FRAGILE, Map.of(0, 1), Map.of(1, 2)).hashCode(),
                one.hashCode());
        assertNotEquals(new RuneSlotDistribution(ItemPurity.POLISHED, Map.of(0, 1), Map.of(1, 2)), one);
        assertTrue(one.toString().contains("FRAGILE"));
    }
}
