package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.core.item.ItemRarity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rules every augment in the launch catalogue keeps (see {@code docs/SKILL_AUGMENTS.md}). They check the
 * catalogue against itself rather than restating it, so adding an augment that keeps them needs no change here.
 * {@link SkillAugmentBindingsTest} checks it against the skills and the bound behaviour.
 */
@DisplayName("The launch augment catalogue")
class SkillAugmentsTest {

    private static final List<String> LOCALES =
            List.of("en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)}");

    private final List<SkillAugment> augments = AugmentCatalogue.all();

    @Test
    @DisplayName("gives every augment its own id")
    void uniqueIds() {
        final Set<String> ids = new HashSet<>();
        for (SkillAugment augment : augments) {
            assertTrue(ids.add(augment.getId()), "Two augments have the id " + augment.getId());
        }
    }

    @Test
    @DisplayName("gives every behaviour override a single tier")
    void singleTierOverrides() {
        for (SkillAugment augment : augments) {
            if (augment.getKind().isOverride()) {
                assertEquals(1, augment.getTiers(), augment.getId() + " is a behaviour override with tiers");
            }
        }
    }

    @Test
    @DisplayName("reaches Mythical only with a single-tier skill-specific override")
    void onlySingleTierSkillOverridesAreMythical() {
        for (SkillAugment augment : augments) {
            if (augment.rarity(augment.getTiers()) == ItemRarity.MYTHICAL) {
                assertEquals(AugmentKind.SKILL_OVERRIDE, augment.getKind(), augment.getId());
                assertEquals(1, augment.getTiers(), augment.getId());
            }
        }
    }

    @Test
    @DisplayName("makes each tier of a level or stat augment stronger than the one below it")
    void levelAndStatTiers() {
        for (SkillAugment augment : augments) {
            if (augment.getKind().isOverride()) {
                continue;
            }
            for (int tier = 2; tier <= augment.getTiers(); tier++) {
                final List<Double> below = augment.defaultValues(tier - 1);
                final List<Double> at = augment.defaultValues(tier);
                boolean stronger = false;
                for (int i = 0; i < at.size(); i++) {
                    final String value = augment.getValues().get(i).name();
                    assertTrue(at.get(i) >= below.get(i),
                            augment.getId() + "'s " + value + " drops at tier " + tier);
                    stronger |= at.get(i) > below.get(i);
                }
                assertTrue(stronger, augment.getId() + "'s tier " + tier + " is no stronger than tier " + (tier - 1));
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
        assertEquals(0.70, byId.get("multishot").defaultValue(AugmentValueKeys.DAMAGE, 1), 1e-9);
        assertEquals(ItemRarity.EPIC, byId.get("pierce").rarity(1));
        assertEquals(2, byId.get("pierce").defaultValue(AugmentValueKeys.PIERCES, 1), 1e-9);
        assertEquals(ItemRarity.EPIC, byId.get("blood-pact").rarity(1));
        assertEquals(0.75, byId.get("blood-pact").defaultValue(AugmentValueKeys.DAMAGE, 1), 1e-9);
        assertEquals(ItemRarity.LEGENDARY, byId.get("ambush").rarity(1));
        assertEquals(180, byId.get("ambush").defaultValue(AugmentValueKeys.ARC, 1), 1e-9);
        assertEquals(1, byId.get("shadowstep").getFormerTiers());
    }

    @Test
    @DisplayName("has a name and a description that uses every value, in every shipped language")
    void translations() throws IOException {
        final List<String> problems = new ArrayList<>();
        for (String locale : LOCALES) {
            final Properties text = load(locale);
            for (SkillAugment augment : augments) {
                problems.addAll(translationProblems(augment, text, locale));
            }
        }
        assertEquals(List.of(), problems);
    }

    private static List<String> translationProblems(SkillAugment augment, Properties text, String locale) {
        final List<String> problems = new ArrayList<>();
        final String where = augment.getId() + " (" + locale + ")";
        if (!text.containsKey("champions.augment." + augment.getId() + ".name")) {
            problems.add(where + " has no name");
        }
        final String base = augment.descriptionKey();
        final String lines = text.getProperty(base + ".lines");
        if (lines == null) {
            problems.add(where + " has no description");
            return problems;
        }
        final Set<Integer> used = new TreeSet<>();
        for (int line = 1; line <= Integer.parseInt(lines.trim()); line++) {
            final String textLine = text.getProperty(base + "." + line);
            if (textLine == null) {
                problems.add(where + " is missing " + base + "." + line);
                continue;
            }
            final Matcher matcher = PLACEHOLDER.matcher(textLine);
            while (matcher.find()) {
                used.add(Integer.parseInt(matcher.group(1)));
            }
        }
        final Set<Integer> expected = new TreeSet<>();
        for (int i = 0; i < augment.getValues().size(); i++) {
            expected.add(i);
        }
        if (!expected.equals(used)) {
            problems.add(where + " describes values " + used + " but has " + expected);
        }
        return problems;
    }

    private Properties load(String locale) throws IOException {
        final Properties text = new Properties();
        try (InputStream in = getClass().getClassLoader()
                .getResourceAsStream("translations/champions_" + locale + ".properties")) {
            assertNotNull(in, "No champions translations for " + locale);
            text.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return text;
    }
}
