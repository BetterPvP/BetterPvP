package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The launch catalogue matches {@code docs/SKILL_AUGMENTS.md}.
 */
@DisplayName("The launch augment catalogue")
class SkillAugmentsTest {

    private final List<SkillAugment> augments = SkillAugments.launch();

    @Test
    @DisplayName("has 56 augments with unique ids")
    void count() {
        assertEquals(56, augments.size());
        assertEquals(56, augments.stream().map(SkillAugment::getId).distinct().count());
    }

    @Test
    @DisplayName("has the documented number of each kind and the documented drop weights")
    void kindsAndWeights() {
        final Map<AugmentKind, Integer> counts = new EnumMap<>(AugmentKind.class);
        final Map<AugmentKind, Integer> weights = new EnumMap<>(AugmentKind.class);
        for (SkillAugment augment : augments) {
            counts.merge(augment.getKind(), 1, Integer::sum);
            weights.merge(augment.getKind(), augment.getDropWeight(), Integer::sum);
        }
        assertEquals(Map.of(AugmentKind.LEVEL, 4, AugmentKind.STAT, 5, AugmentKind.GENERIC_OVERRIDE, 5,
                AugmentKind.SKILL_OVERRIDE, 42), counts);
        assertEquals(Map.of(AugmentKind.LEVEL, 205, AugmentKind.STAT, 410, AugmentKind.GENERIC_OVERRIDE, 145,
                AugmentKind.SKILL_OVERRIDE, 358), weights);
    }

    @Test
    @DisplayName("has a tier at Mythical only for the documented Mythicals, which are single-tier skill overrides")
    void onlyDocumentedMythicals() {
        final Set<String> mythical = Set.of("rewind", "vanishing-act", "headhunter", "aftershock",
                "twin-gale", "volley", "double-tether",
                "ball-lightning",
                // Warlock third wave (CLANS-304)
                "martyr", "twin-shade",
                // Knight third wave (CLANS-305)
                "counterstrike", "phalanx");
        for (SkillAugment augment : augments) {
            final boolean isMythical = augment.rarity(augment.getTiers()) == ItemRarity.MYTHICAL;
            assertEquals(mythical.contains(augment.getId()), isMythical, augment.getId());
            if (isMythical) {
                assertEquals(AugmentKind.SKILL_OVERRIDE, augment.getKind(), augment.getId());
                assertEquals(1, augment.getTiers(), augment.getId());
            }
        }
    }

    @Test
    @DisplayName("has the documented skill-specific overrides per role, and every behaviour override has a single tier")
    void singleTierOverrides() {
        final Map<Object, Integer> perRole = new HashMap<>();
        for (SkillAugment augment : augments) {
            if (augment.getKind().isOverride()) {
                assertEquals(1, augment.getTiers(), augment.getId());
            }
            if (augment.getKind() == AugmentKind.SKILL_OVERRIDE) {
                perRole.merge(augment.getSkillRole(), 1, Integer::sum);
            }
        }
        assertEquals(6, perRole.size());
        // Two each in the first wave, plus the Assassin (CLANS-299) and Knight and Brute (CLANS-300) and Ranger (CLANS-301) second waves,
        // and the Mage (CLANS-303), Warlock (CLANS-304) and Knight (CLANS-305) third waves
        final Map<Role, Integer> expected = Map.of(Role.ASSASSIN, 9, Role.KNIGHT, 8, Role.BRUTE, 6,
                Role.RANGER, 8,
                Role.MAGE, 5,
                Role.WARLOCK, 6);
        perRole.forEach((role, count) -> assertEquals(expected.getOrDefault(role, 2), count,
                "Skill-specific overrides of " + role));
    }

    @Test
    @DisplayName("level and stat augments keep their tiers")
    void levelAndStatTiers() {
        final Map<String, Integer> expected = Map.of("sword-mastery", 2, "axe-mastery", 2, "bow-mastery", 2,
                "passive-mastery", 1, "swiftness", 4, "efficiency", 4, "potency", 3, "persistence", 3, "expanse", 3);
        for (SkillAugment augment : augments) {
            if (!augment.getKind().isOverride()) {
                assertEquals(expected.get(augment.getId()), augment.getTiers(), augment.getId());
            }
        }
    }

    @Test
    @DisplayName("an override cut down to one tier keeps its old top tier's values and rarity")
    void cutDownOverridesKeepTheirTopTier() {
        final Map<String, SkillAugment> byId = new HashMap<>();
        augments.forEach(augment -> byId.put(augment.getId(), augment));
        assertEquals(3, byId.get("multishot").getFormerTiers());
        assertEquals(ItemRarity.LEGENDARY, byId.get("multishot").rarity(1));
        assertEquals(0.70, byId.get("multishot").value(AugmentValueKeys.DAMAGE, 1), 1e-9);
        assertEquals(ItemRarity.EPIC, byId.get("pierce").rarity(1));
        assertEquals(2, byId.get("pierce").value(AugmentValueKeys.PIERCES, 1), 1e-9);
        assertEquals(ItemRarity.EPIC, byId.get("blood-pact").rarity(1));
        assertEquals(0.75, byId.get("blood-pact").value(AugmentValueKeys.DAMAGE, 1), 1e-9);
        assertEquals(ItemRarity.LEGENDARY, byId.get("ambush").rarity(1));
        assertEquals(180, byId.get("ambush").value(AugmentValueKeys.ARC, 1), 1e-9);
        assertEquals(1, byId.get("shadowstep").getFormerTiers());
    }

    @Test
    @DisplayName("has an English name and a description that uses every value")
    void translations() throws IOException {
        final Properties english = new Properties();
        try (InputStream in = getClass().getClassLoader()
                .getResourceAsStream("translations/champions_en.properties")) {
            english.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        final Pattern placeholder = Pattern.compile("\\{(\\d+)}");
        for (SkillAugment augment : augments) {
            assertTrue(english.containsKey("champions.augment." + augment.getId() + ".name"), augment.getId());
            final String base = augment.descriptionKey();
            final String lines = english.getProperty(base + ".lines");
            assertTrue(lines != null, "No description for " + augment.getId());
            final Set<Integer> used = new TreeSet<>();
            for (int line = 1; line <= Integer.parseInt(lines); line++) {
                final String text = english.getProperty(base + "." + line);
                assertTrue(text != null, base + "." + line + " is missing");
                final Matcher matcher = placeholder.matcher(text);
                while (matcher.find()) {
                    used.add(Integer.parseInt(matcher.group(1)));
                }
            }
            final Set<Integer> expected = new TreeSet<>();
            for (int i = 0; i < augment.getValues().size(); i++) {
                expected.add(i);
            }
            assertEquals(expected, used, augment.getId() + " description placeholders");
        }
    }
}
