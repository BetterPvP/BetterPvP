package me.mykindos.betterpvp.core.world.settler.recruit;

import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlerOddsTest {

    @Test
    void ac1_rarityComesUpInProportionToItsWeight() {
        final Map<SettlerRarity, Double> rarities = new EnumMap<>(SettlerRarity.class);
        rarities.put(SettlerRarity.COMMON, 3.0);
        rarities.put(SettlerRarity.LEGENDARY, 1.0);
        final SettlerOdds odds = new SettlerOdds(rarities, Map.of());
        final Random random = new Random(1);

        int legendary = 0;
        for (int i = 0; i < 10_000; i++) {
            if (odds.rarity(random) == SettlerRarity.LEGENDARY) {
                legendary++;
            }
        }
        assertTrue(legendary > 2_200 && legendary < 2_800, "about a quarter, got " + legendary);
    }

    @Test
    void ac1_negativeWeightsCountAsZeroAndNoWeightRollsCommon() {
        final Map<SettlerRarity, Double> rarities = new EnumMap<>(SettlerRarity.class);
        rarities.put(SettlerRarity.LEGENDARY, -5.0);
        rarities.put(SettlerRarity.RARE, 1.0);
        final SettlerOdds odds = new SettlerOdds(rarities, Map.of());
        final Random random = new Random(1);
        for (int i = 0; i < 1_000; i++) {
            assertEquals(SettlerRarity.RARE, odds.rarity(random));
        }

        assertEquals(SettlerRarity.COMMON, new SettlerOdds(Map.of(), Map.of()).rarity(new Random(1)));
        assertEquals(SettlerRarity.COMMON, new SettlerOdds(Map.of(SettlerRarity.RARE, 0.0), Map.of())
                .rarity(new Random(1)));
    }

    @Test
    void ac2_kindComesUpByWeight() {
        final SettlerOdds odds = new SettlerOdds(Map.of(),
                Map.of(SettlerKind.WORKER, 1.0, SettlerKind.RESIDENT, 1.0));
        final Random random = new Random(1);

        int workers = 0;
        for (int i = 0; i < 10_000; i++) {
            if (odds.kind(random) == SettlerKind.WORKER) {
                workers++;
            }
        }
        assertTrue(workers > 4_500 && workers < 5_500, "about half, got " + workers);
    }

    @Test
    void ac2_nothingToPickGivesAResident() {
        assertEquals(SettlerKind.RESIDENT, new SettlerOdds(Map.of(), Map.of()).kind(new Random(1)));
        assertEquals(SettlerKind.RESIDENT,
                new SettlerOdds(Map.of(), Map.of(SettlerKind.WORKER, -1.0)).kind(new Random(1)));
        assertNull(SettlerOdds.pick(Map.of("worker", 0.0), new Random(1)));
    }
}
