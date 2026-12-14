package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsBindingsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.item.ArmorFeature;
import me.mykindos.betterpvp.champions.item.WeaponsFeature;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.ComponentWrapper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Augment Crystal lore (CLANS-223): what an augment does, the skills it affects and its values at every tier, in every
 * shipped language, wrapped per viewer as it is at the packet boundary.
 */
@DisplayName("Augment Crystal lore")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AugmentLoreTest {

    private static final List<String> LOCALES =
            List.of("en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms");

    private PluginHarness<Champions, ChampionsBindingsComponent> harness;
    private SkillAugmentRegistry augments;

    @BeforeAll
    void boot() {
        harness = ChampionsHarness.bootBindings(WeaponsFeature.class, ArmorFeature.class, AugmentsFeature.class);
        augments = harness.getComponent().skillAugmentRegistry();
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(AugmentLoreTest.class.getClassLoader(), "translations.core");
        TranslationService.translator().registerBundle(AugmentLoreTest.class.getClassLoader(),
                "translations.champions");
    }

    @AfterAll
    void stop() {
        harness.close();
    }

    @Test
    @DisplayName("a stat crystal shows what it does, its target and the value at every tier")
    void statCrystal() {
        assertEquals(List.of(
                "Skill cooldowns are 12% shorter.",
                "",
                "Affects the weapon's skill, or both passives on armour.",
                "",
                "By tier:",
                "I Cooldown 8%",
                "II Cooldown 12%",
                "III Cooldown 16%",
                "IV Cooldown 20%"), lore(tier("swiftness", 2), Locale.ENGLISH));
    }

    @Test
    @DisplayName("a skill override names its skill and role, and has no tier list with one tier")
    void skillOverrideCrystal() {
        assertEquals(List.of(
                "Blink teleports you behind the enemy you are looking at, facing them. No De-Blink. "
                        + "Increases its cooldown by 2s.",
                "",
                "Affects Blink (Assassin)."), lore(tier("shadowstep", 1), Locale.ENGLISH));
    }

    @Test
    @DisplayName("a multiplier reads as a percentage change, worded by which way it goes")
    void multipliersReadAsPercentageChanges() {
        assertEquals("Area skills have their radius reduced by 35%, but deal 45% more damage and effect strength.",
                lore(tier("concentrated", 1), Locale.ENGLISH).getFirst());
        assertEquals("Increases Threatening Shout's radius by 50%.",
                lore(tier("bellow", 1), Locale.ENGLISH).getFirst());
        assertEquals("Increases Fortitude's healing by 100% while you are below 30% health.",
                lore(tier("iron-will", 1), Locale.ENGLISH).getFirst());

        for (SkillAugment augment : augments.getAugments()) {
            for (String language : LOCALES) {
                final List<String> lines = lore(tier(augment.getId(), 1), Locale.forLanguageTag(language));
                assertTrue(lines.stream().noneMatch(line -> line.contains("×")),
                        augment.getId() + " " + language + ": " + lines);
            }
        }
    }

    @Test
    @DisplayName("the lore doesn't name the augment's kind, in any language")
    void noKindLine() {
        for (SkillAugment augment : augments.getAugments()) {
            final List<String> lines = lore(tier(augment.getId(), 1), Locale.ENGLISH);
            assertTrue(lines.stream().noneMatch(line -> line.endsWith(" augment") || line.contains(" augment, tier ")),
                    augment.getId() + ": " + lines);
        }
    }

    @Test
    @DisplayName("a description translated as several lines wraps as one paragraph, at word boundaries")
    void descriptionWrapsAsOneParagraph() {
        assertEquals(List.of(
                "Whirlwind Sword becomes a 3s",
                "channel that pulls enemies in",
                "every 0.5s, dealing 40%",
                "damage. You are slowed while",
                "channelling.",
                "",
                "Affects Whirlwind Sword (Brute)."), wrappedLore(tier("maelstrom", 1), Locale.ENGLISH));
    }

    @Test
    @DisplayName("a Chinese or Japanese description is joined without a space between its translated lines")
    void cjkDescriptionJoinsWithoutSpace() {
        final String zh = String.join("", wrappedLore(tier("maelstrom", 1), Locale.CHINESE));
        assertTrue(zh.contains("拉近，造成"), zh);
        final String ja = String.join("", wrappedLore(tier("maelstrom", 1), Locale.JAPANESE));
        assertTrue(ja.contains("引き寄せて40%"), ja);
    }

    @Test
    @DisplayName("no wrapped lore line starts with punctuation or a space, in any language")
    void noLineStartsWithPunctuation() {
        for (SkillAugment augment : augments.getAugments()) {
            for (int tier = 1; tier <= augment.getTiers(); tier++) {
                final SkillAugmentTier socketable = tier(augment.getId(), tier);
                for (String language : LOCALES) {
                    for (String line : wrappedLore(socketable, Locale.forLanguageTag(language))) {
                        if (line.isEmpty()) {
                            continue;
                        }
                        final char first = line.charAt(0);
                        assertFalse(Character.isWhitespace(first) || ".,;:!?)]}%»，。、：；！？）」』".indexOf(first) >= 0,
                                augment.getId() + " " + language + ": '" + line + "'");
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("an augment that needs a tag says so, and keeps the tag for lore")
    void tagRequirement() {
        final SkillAugment expanse = augments.getAugment("expanse").orElseThrow();
        assertEquals(Set.of(SkillTag.AREA), expanse.getRequiredTags());
        assertTrue(lore(tier("expanse", 1), Locale.ENGLISH).contains("Only skills tagged AoE."));
        assertTrue(lore(tier("echo", 1), Locale.ENGLISH).stream()
                .anyMatch(line -> line.startsWith("Only skills with a cooldown")));
    }

    @Test
    @DisplayName("tier lines leave out values that are the same at every tier")
    void tierLinesShowOnlyChangingValues() {
        // Multishot as it was, with three tiers: damage changes with the tier, the spread and cooldown don't
        final SkillAugment tiered = SkillAugment.builder(AugmentId.of("multishot"), "Multishot",
                AugmentKind.GENERIC_OVERRIDE, ItemRarity.RARE, 3)
                .target(AugmentTarget.ACTIVE).requires(SkillTag.PROJECTILE)
                .value(AugmentValueKey.number("projectiles"), 3)
                .value(AugmentValueKey.degrees("spread"), 15)
                .value(AugmentValueKey.percent("damage"), 0.50, 0.60, 0.70)
                .value(AugmentValueKey.multiplier("cooldown-multiplier"), 1.2)
                .rerollWeight(35).build();
        final List<String> lines = lore(new SkillAugmentTier(tiered, 1, mock(AugmentItemTypes.class)), Locale.ENGLISH);
        final List<String> tiers = lines.subList(lines.indexOf("By tier:") + 1, lines.size());
        assertEquals(3, tiers.size());
        assertTrue(tiers.stream().noneMatch(line -> line.contains("Spread")), tiers.toString());
        assertTrue(lines.getFirst().endsWith(" Increases the skill's cooldown by 20%."), lines.getFirst());
    }

    @Test
    @DisplayName("a single-tier behaviour override has no tier lines and no numeral")
    void singleTierOverrideHasNoTierLines() {
        final SkillAugmentTier multishot = tier("multishot", 1);
        assertFalse(lore(multishot, Locale.ENGLISH).contains("By tier:"));
        assertEquals("Multishot", multishot.getName());
        assertEquals("Augment: Multishot", plain(multishot.getDisplayName(), Locale.ENGLISH));
    }

    @Test
    @DisplayName("a crystal is named Augment: <name>, with a tier numeral only when the augment has tiers")
    void crystalNames() {
        assertEquals("Augment: Swiftness II", plain(tier("swiftness", 2).getDisplayName(), Locale.ENGLISH));
        assertEquals("Augment: Shadowstep", plain(tier("shadowstep", 1).getDisplayName(), Locale.ENGLISH));

        for (SkillAugment augment : augments.getAugments()) {
            final String name = plain(augment.displayName(), Locale.ENGLISH);
            for (int tier = 1; tier <= augment.getTiers(); tier++) {
                final String expected = "Augment: " + name
                        + (augment.getTiers() > 1 ? " " + SkillAugment.numeral(tier) : "");
                assertEquals(expected, plain(tier(augment.getId(), tier).getDisplayName(), Locale.ENGLISH));
            }
        }
    }

    @Test
    @DisplayName("every crystal's lore resolves in every shipped language")
    void everyLanguageResolves() {
        for (SkillAugment augment : augments.getAugments()) {
            for (int tier = 1; tier <= augment.getTiers(); tier++) {
                final SkillAugmentTier socketable = tier(augment.getId(), tier);
                for (String language : LOCALES) {
                    final Locale locale = Locale.forLanguageTag(language);
                    final List<String> lines = lore(socketable, locale);
                    lines.forEach(line -> assertFalse(line.contains("champions.") || line.contains("core."),
                            augment.getId() + " " + language + ": " + line));
                    assertFalse(plain(socketable.getDisplayName(), locale).contains("champions."));
                }
            }
        }
    }

    private List<String> lore(SkillAugmentTier tier, Locale locale) {
        return tier.getItemDescriptionLines().stream().map(line -> plain(line, locale)).toList();
    }

    /** The lore as a player sees it: rendered into {@code locale}, then word-wrapped where it was marked to be. */
    private List<String> wrappedLore(SkillAugmentTier tier, Locale locale) {
        return tier.getItemDescriptionLines().stream()
                .flatMap(line -> ComponentWrapper.wrapIfMarked(Translations.render(line, locale)).stream())
                .map(line -> PlainTextComponentSerializer.plainText().serialize(line).stripTrailing())
                .toList();
    }

    private static String plain(Component component, Locale locale) {
        return PlainTextComponentSerializer.plainText().serialize(Translations.render(component, locale));
    }

    private SkillAugmentTier tier(String id, int tier) {
        return augments.getTier(augments.getAugment(id).orElseThrow().socketableKey(tier)).orElseThrow();
    }
}
