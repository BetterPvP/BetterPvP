package me.mykindos.betterpvp.core.world.settler;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlerGeneratorTest {

    private final SettlerGenerator generator = new SettlerGenerator();

    private static SettlerTable table() {
        return new SettlerTable(
                List.of("Aldric"), List.of("Tanner"),
                Map.of("dungeon", List.of("history.dungeon")));
    }

    private static SettlerTemplate template(SettlerRarity rarity, SettlerKind kind) {
        return SettlerTemplate.builder().rarity(rarity).kind(kind).source("dungeon")
                .historyArg("the Sunken Keep").build();
    }

    private Settler roll(SettlerRarity rarity, SettlerKind kind, long seed) {
        return generator.roll(template(rarity, kind), table(), new Random(seed));
    }

    @Test
    void ac16_aRolledSettlerHasANewIdAndTheTemplatesRarityAndKind() {
        final Set<UUID> ids = new HashSet<>();
        for (long seed = 0; seed < 50; seed++) {
            final Settler settler = roll(SettlerRarity.RARE, SettlerKind.WORKER, seed);
            assertTrue(ids.add(settler.getId()));
            assertEquals(SettlerRarity.RARE, settler.getRarity());
            assertEquals(SettlerKind.WORKER, settler.getKind());
        }
        assertEquals(SettlerKind.RESIDENT, roll(SettlerRarity.COMMON, SettlerKind.RESIDENT, 1).getKind());
    }

    @Test
    void ac17_itGetsANameAndAHistoryFromTheTable() {
        final Settler builder = roll(SettlerRarity.COMMON, SettlerKind.WORKER, 1);
        assertEquals("Aldric Tanner", builder.getName());
        assertEquals("history.dungeon", builder.getHistory());
        assertEquals(List.of("the Sunken Keep"), builder.getHistoryArgs());

        final SettlerTable noBynames = new SettlerTable(List.of("Aldric", "Wren"), List.of(),
                Map.of("dock", List.of("history.dock.a", "history.dock.b")));
        final Set<String> histories = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) {
            final Settler settler = generator.roll(SettlerTemplate.builder().rarity(SettlerRarity.COMMON)
                    .kind(SettlerKind.RESIDENT)
                    .source("dock").historyArg("Saltmere").build(), noBynames, new Random(seed));
            assertTrue(List.of("Aldric", "Wren").contains(settler.getName()));
            histories.add(settler.getHistory());
            assertEquals(List.of("Saltmere"), settler.getHistoryArgs());
        }
        assertEquals(Set.of("history.dock.a", "history.dock.b"), histories);

        final Settler unsourced = generator.roll(SettlerTemplate.builder().rarity(SettlerRarity.COMMON)
                    .kind(SettlerKind.RESIDENT)
                .source("nowhere").historyArg("x").build(), noBynames, new Random(1));
        assertNull(unsourced.getHistory());
        assertTrue(unsourced.getHistoryArgs().isEmpty());
    }
}
