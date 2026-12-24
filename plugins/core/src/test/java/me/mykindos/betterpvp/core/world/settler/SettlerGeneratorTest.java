package me.mykindos.betterpvp.core.world.settler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlerGeneratorTest {

    private static final int ROLLS = 4_000;

    private final ProfessionRegistry professions = new ProfessionRegistry();
    private final SettlerGenerator generator = new SettlerGenerator(professions);

    private static SettlerTable table() {
        return new SettlerTable(
                Map.of(SettlerRarity.COMMON, new RarityNumbers(1),
                        SettlerRarity.LEGENDARY, new RarityNumbers(2.2)),
                List.of("Aldric"), List.of("Tanner"),
                Map.of("dungeon", List.of("history.dungeon")));
    }

    @BeforeEach
    void setUp() {
        professions.register(Profession.construction("builder", "builder", List.of("mason", "smith")));
        professions.register(Profession.workplace("farmer", "farmer", "farm"));
    }

    private static SettlerTemplate template(SettlerRarity rarity, String profession) {
        return SettlerTemplate.builder().rarity(rarity).profession(profession).source("dungeon")
                .historyArg("the Sunken Keep").build();
    }

    private Settler roll(SettlerRarity rarity, String profession, long seed) {
        return generator.roll(template(rarity, profession), table(), new Random(seed));
    }

    @Test
    void ac16_aRolledSettlerHasANewIdAndTheTemplatesRarityAndProfession() {
        final Set<UUID> ids = new HashSet<>();
        for (long seed = 0; seed < 50; seed++) {
            final Settler settler = roll(SettlerRarity.RARE, "farmer", seed);
            assertTrue(ids.add(settler.getId()));
            assertEquals(SettlerRarity.RARE, settler.getRarity());
            assertEquals("farmer", settler.getProfession());
        }
        assertNull(roll(SettlerRarity.COMMON, null, 1).getProfession());
        assertThrows(IllegalArgumentException.class, () -> roll(SettlerRarity.COMMON, "wizard", 1));
    }

    @Test
    void ac17_itGetsANameAndAHistoryFromTheTable() {
        final Settler builder = roll(SettlerRarity.COMMON, "builder", 1);
        assertEquals("Aldric Tanner", builder.getName());
        assertEquals("history.dungeon", builder.getHistory());
        assertEquals(List.of("the Sunken Keep"), builder.getHistoryArgs());

        final SettlerTable noBynames = new SettlerTable(Map.of(), List.of("Aldric", "Wren"), List.of(),
                Map.of("dock", List.of("history.dock.a", "history.dock.b")));
        final Set<String> histories = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) {
            final Settler settler = generator.roll(SettlerTemplate.builder().rarity(SettlerRarity.COMMON)
                    .source("dock").historyArg("Saltmere").build(), noBynames, new Random(seed));
            assertTrue(List.of("Aldric", "Wren").contains(settler.getName()));
            histories.add(settler.getHistory());
            assertEquals(List.of("Saltmere"), settler.getHistoryArgs());
        }
        assertEquals(Set.of("history.dock.a", "history.dock.b"), histories);

        final Settler unsourced = generator.roll(SettlerTemplate.builder().rarity(SettlerRarity.COMMON)
                .source("nowhere").historyArg("x").build(), noBynames, new Random(1));
        assertNull(unsourced.getHistory());
        assertTrue(unsourced.getHistoryArgs().isEmpty());
    }

    @Test
    void ac18_aProfessionalRollsOneOfItsSpecialtiesEvenly() {
        final Random random = new Random(42);
        int masons = 0;
        for (int i = 0; i < ROLLS; i++) {
            final String specialty = generator.roll(template(SettlerRarity.COMMON, "builder"), table(), random)
                    .getSpecialty();
            assertNotNull(specialty);
            assertTrue(List.of("mason", "smith").contains(specialty));
            if (specialty.equals("mason")) {
                masons++;
            }
        }
        assertEquals(0.5, masons / (double) ROLLS, 0.04);
        assertNull(roll(SettlerRarity.COMMON, "farmer", 1).getSpecialty());
        assertNull(roll(SettlerRarity.COMMON, null, 1).getSpecialty());
    }

    @Test
    void ac24_statsAreReadFromTheTableWhenUsed() {
        final Settler rare = roll(SettlerRarity.RARE, "builder", 1);
        final Settler common = roll(SettlerRarity.COMMON, "builder", 2);
        final SettlerTable table = new SettlerTable(Map.of(
                SettlerRarity.COMMON, new RarityNumbers(1.0),
                SettlerRarity.RARE, new RarityNumbers(1.4)), List.of(), List.of(), Map.of());

        assertEquals(1.4, table.rarity(rare.getRarity()).getStats());
        assertEquals(1.0, table.rarity(common.getRarity()).getStats());

        final SettlerTable changed = new SettlerTable(Map.of(
                SettlerRarity.RARE, new RarityNumbers(1.6)), List.of(), List.of(), Map.of());
        assertEquals(1.6, changed.rarity(rare.getRarity()).getStats());
    }
}
