package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.core.item.ItemRarity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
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
    @DisplayName("has 26 augments with unique ids")
    void count() {
        assertEquals(26, augments.size());
        assertEquals(26, augments.stream().map(SkillAugment::getId).distinct().count());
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
                AugmentKind.SKILL_OVERRIDE, 12), counts);
        assertEquals(Map.of(AugmentKind.LEVEL, 205, AugmentKind.STAT, 410, AugmentKind.GENERIC_OVERRIDE, 145,
                AugmentKind.SKILL_OVERRIDE, 156), weights);
    }

    @Test
    @DisplayName("never has a tier at Mythical")
    void neverMythical() {
        for (SkillAugment augment : augments) {
            assertTrue(augment.rarity(augment.getTiers()).ordinal() <= ItemRarity.LEGENDARY.ordinal(),
                    augment.getId());
        }
    }

    @Test
    @DisplayName("has one skill-specific augment per role that is a single-tier Legendary")
    void legendaryPerRole() {
        final Set<Object> roles = new HashSet<>();
        for (SkillAugment augment : augments) {
            if (augment.getKind() == AugmentKind.SKILL_OVERRIDE && augment.getBaseRarity() == ItemRarity.LEGENDARY) {
                assertEquals(1, augment.getTiers(), augment.getId());
                assertTrue(roles.add(augment.getSkillRole()), "Two legendaries for " + augment.getSkillRole());
            }
        }
        assertEquals(6, roles.size());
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
