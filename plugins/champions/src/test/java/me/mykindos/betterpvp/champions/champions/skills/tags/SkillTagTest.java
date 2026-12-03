package me.mykindos.betterpvp.champions.champions.skills.tags;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargeSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareArrowSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Skill tags, checked on every skill Champions loads, and the selectors augments filter skills with. */
@DisplayName("Skill tags")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SkillTagTest {

    private static final SkillSelector WEAPON_SKILLS = SkillSelector.ANY.ofTypes(SkillType.SWORD, SkillType.AXE, SkillType.BOW);

    private PluginHarness<Champions, ChampionsComponent> harness;
    private ChampionsSkillManager manager;
    private List<Skill> skills;

    @BeforeAll
    void loadSkills() {
        harness = ChampionsHarness.boot();
        manager = harness.getComponent().skillManager();
        manager.loadSkills();
        skills = new ArrayList<>(manager.getObjects().values());
    }

    @AfterAll
    void stop() {
        harness.close();
    }

    List<Skill> skills() {
        return skills;
    }

    private Skill skill(String name) {
        return skills.stream().filter(skill -> skill.getName().equalsIgnoreCase(name)).findFirst()
                .orElseThrow(() -> new AssertionError("No skill named " + name));
    }

    private static Set<String> names(List<Skill> skills) {
        return skills.stream().map(skill -> skill.getName().toLowerCase(Locale.ROOT)).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> lower(String... names) {
        return java.util.Arrays.stream(names).map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toCollection(TreeSet::new));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(SkillTag.class)
    @DisplayName("each shown tag has an English label")
    void everyLoreTagIsTranslated(SkillTag tag) throws IOException {
        if (tag.getTranslationKey() == null) {
            return;
        }
        final Properties english = new Properties();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("translations/champions_en.properties")) {
            english.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        assertNotNull(english.getProperty(tag.getTranslationKey()), "No English label for " + tag);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("skills")
    @DisplayName("follow the skill's marker types")
    void markersGiveTags(Skill skill) {
        final Set<SkillTag> tags = skill.getSkillTags();
        if (skill instanceof PrepareArrowSkill) {
            assertTrue(tags.containsAll(Set.of(SkillTag.ARROW, SkillTag.PROJECTILE)), skill.getName() + " prepares an arrow");
        }
        assertEquals(skill instanceof ChargeSkill, tags.contains(SkillTag.CHARGE), skill.getName());
        assertEquals(skill instanceof ChannelSkill && !(skill instanceof ChargeSkill), tags.contains(SkillTag.CHANNEL), skill.getName());
        assertEquals(tags, Set.copyOf(skill.getSkillTags()), "Tags must not change between calls");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("skills")
    @DisplayName("are listed in lore, in tag order")
    void loreRendersTags(Skill skill) {
        final List<String> expected = skill.getSkillTags().stream()
                .map(SkillTag::getTranslationKey).filter(java.util.Objects::nonNull).toList();
        final Component lore = skill.getTags();
        if (expected.isEmpty()) {
            assertEquals(null, lore, skill.getName() + " has no tags to show");
            return;
        }
        final List<String> rendered = lore.children().stream()
                .filter(TranslatableComponent.class::isInstance)
                .map(child -> ((TranslatableComponent) child).key())
                .toList();
        assertEquals(expected, rendered, skill.getName());
    }

    @Test
    @DisplayName("mark every projectile weapon skill in the launch catalogue")
    void projectileWeaponSkills() {
        assertEquals(lower("Battlebind", "Blizzard", "Blood Sphere", "Block Toss", "Explosive Arrow", "Fire Blast",
                        "Flesh Hook", "Ice Prison", "Inferno", "Levitating Shot", "Lightning Orb", "Magnetic Axe",
                        "Mark of the Wolf", "Marked for Death", "Napalm Arrow", "Pestilence", "Phantom Blade",
                        "Roped Arrow", "Silencing Arrow", "Skullsplitter", "Smoke Arrow", "Storm Sphere", "Tether Shot",
                        "Toxic Arrow", "Tri-Shot", "Wind Dagger"),
                names(manager.getSkills(WEAPON_SKILLS.withTags(SkillTag.PROJECTILE))));
    }

    @Test
    @DisplayName("mark every area skill the design names")
    void areaSkills() {
        final Set<String> area = names(manager.getSkills(SkillSelector.tagged(SkillTag.AREA)));
        assertTrue(area.containsAll(lower("Fire Blast", "Lightning Orb", "Ice Prison", "Seismic Slam", "Whirlwind Sword",
                "Explosive Arrow", "Napalm Arrow", "Storm Sphere", "Blood Sphere", "Bloodshed", "Defensive Aura",
                "Battle Taunt", "Threatening Shout")), "Missing area skills, have " + area);
    }

    @Test
    @DisplayName("mark skills delivered through melee hits")
    void meleeSkills() {
        final Set<String> melee = names(manager.getSkills(SkillSelector.tagged(SkillTag.MELEE)));
        assertTrue(melee.containsAll(lower("Backstab", "Hilt Smash", "Sever", "Leech", "Cleave", "Riposte")),
                "Missing melee skills, have " + melee);
        assertFalse(melee.contains("fire blast"));
    }

    @Test
    @DisplayName("a selector filters on tags, slot and role together")
    void selectorCombinesFilters() {
        final SkillSelector mageAxeProjectiles = SkillSelector.tagged(SkillTag.PROJECTILE)
                .ofTypes(SkillType.AXE).ofRoles(Role.MAGE);
        assertEquals(lower("Fire Blast", "Ice Prison", "Lightning Orb"), names(manager.getSkills(mageAxeProjectiles)));

        final SkillSelector echo = SkillSelector.tagged(SkillTag.COOLDOWN)
                .withoutTags(SkillTag.TOGGLE, SkillTag.CHANNEL, SkillTag.MOVEMENT);
        assertTrue(echo.test(skill("Fire Blast")));
        assertFalse(echo.test(skill("Blink")), "Blink is a movement skill");
        assertFalse(echo.test(skill("Evade")), "Evade is a channel");
    }

    @Test
    @DisplayName("a global skill never matches a role limit")
    void globalSkillsHaveNoRole() {
        final Skill swim = skill("Swim");
        assertTrue(SkillSelector.ANY.test(swim));
        for (Role role : Role.values()) {
            assertFalse(SkillSelector.ANY.ofRoles(role).test(swim));
        }
    }
}
