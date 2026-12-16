package me.mykindos.betterpvp.champions.champions.skills;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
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
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.function.IntToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * What every skill Champions loads promises, checked on each of them through the real component: it sits in the slot
 * and role its folder says, its text resolves at every level, and levelling it never makes it cost more.
 */
@DisplayName("Every skill")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SkillContractTest {

    private PluginHarness<Champions, ChampionsComponent> harness;
    private List<Skill> skills;
    private final Properties english = new Properties();

    @BeforeAll
    void loadSkills() throws IOException {
        harness = ChampionsHarness.boot();
        final ChampionsSkillManager manager = harness.getComponent().skillManager();
        manager.loadSkills();
        skills = new ArrayList<>(manager.getObjects().values());
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("translations/champions_en.properties")) {
            english.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    @AfterAll
    void stop() {
        harness.close();
    }

    List<Skill> skills() {
        return skills;
    }

    @Test
    @DisplayName("are all loaded, each under its own name")
    void everySkillIsLoadedOnce() {
        final Set<String> names = new HashSet<>();
        for (Skill skill : skills) {
            assertTrue(names.add(skill.getName().toLowerCase(Locale.ROOT)), "Two skills are named " + skill.getName());
        }
        assertTrue(skills.size() > 100, "Only " + skills.size() + " skills loaded");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("skills")
    @DisplayName("sits in the role and slot its folder names")
    void roleAndSlotMatchTheFolder(Skill skill) {
        final String[] path = skill.getClass().getPackageName().split("\\.");
        final int skillsAt = List.of(path).lastIndexOf("skills");
        final String folder = path[skillsAt + 1];
        if (folder.equals("global")) {
            assertEquals(SkillType.GLOBAL, skill.getType());
            return;
        }
        if (skill.getType() == SkillType.TRAIT) {
            assertTrue(skill.getClassType() != null, skill.getName() + " is a trait of no role");
            return;
        }
        assertEquals(Role.valueOf(folder.toUpperCase(Locale.ROOT)), skill.getClassType(), skill.getName() + "'s role");
        final String slot = path[skillsAt + 2];
        switch (slot) {
            case "sword" -> assertEquals(SkillType.SWORD, skill.getType());
            case "axe" -> assertEquals(SkillType.AXE, skill.getType());
            case "bow" -> assertEquals(SkillType.BOW, skill.getType());
            case "passives" -> assertTrue(skill.getType().isPassive(), skill.getName() + " is a " + skill.getType());
            default -> fail(skill.getName() + " sits in an unknown folder " + slot);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("skills")
    @DisplayName("has its name and every line of its description translated at every level")
    void itsTextResolvesAtEveryLevel(Skill skill) {
        final List<String> missing = new ArrayList<>();
        collectMissingKeys(skill.getDisplayName(), missing);
        for (int level = 1; level <= skill.getMaxLevel(); level++) {
            final Component[] description = skill.getDescription(level);
            assertTrue(description != null && description.length > 0, skill.getName() + " has no description");
            for (Component line : description) {
                collectMissingKeys(line, missing);
            }
        }
        assertEquals(List.of(), missing.stream().distinct().toList(), skill.getName() + " shows untranslated keys");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("skills")
    @DisplayName("never costs more or cools down longer as it levels up")
    void levellingNeverMakesItWorse(Skill skill) {
        if (skill instanceof CooldownSkill cooldown) {
            assertNeverRises(skill, "cooldown", cooldown::getCooldown);
        }
        if (skill instanceof EnergySkill energy) {
            assertNeverRises(skill, "energy", level -> energy.getEnergy(level));
        }
        if (skill instanceof EnergyChannelSkill channel) {
            assertNeverRises(skill, "energy per second", level -> channel.getEnergy(level));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("skills")
    @DisplayName("keeps a positive cooldown and energy cost, and a description, at level 15")
    void staysPositivePastItsMaxLevel(Skill skill) {
        final int level = 15;
        if (skill instanceof CooldownSkill cooldown) {
            assertTrue(cooldown.getCooldown(level) > 0, skill.getName() + "'s cooldown at level " + level);
        }
        if (skill instanceof EnergySkill energy && energy.getEnergy(1) > 0) {
            assertTrue(energy.getEnergy(level) > 0, skill.getName() + "'s energy at level " + level);
        }
        if (skill instanceof EnergyChannelSkill channel && channel.getEnergy(1) > 0) {
            assertTrue(channel.getEnergy(level) > 0, skill.getName() + "'s energy per second at level " + level);
        }
        if (skill instanceof ActiveToggledSkill toggle && toggle.getEnergyStartCost(1) > 0) {
            assertTrue(toggle.getEnergyStartCost(level) > 0, skill.getName() + "'s start cost at level " + level);
        }
        final Component[] description = skill.getDescription(level);
        assertTrue(description != null && description.length > 0, skill.getName() + " has no description at " + level);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("skills")
    @DisplayName("isn't changed by the cooldown and energy floors up to its max level")
    void floorsOnlyApplyPastTheMaxLevel(Skill skill) {
        for (int level = 1; level <= skill.getMaxLevel(); level++) {
            if (skill instanceof CooldownSkill cooldown) {
                assertEquals(cooldown.getBaseCooldown(level), cooldown.getCooldown(level), skill.getName() + "'s cooldown at " + level);
            }
            if (skill instanceof EnergySkill energy) {
                assertEquals(energy.getBaseEnergy(level), energy.getEnergy(level), skill.getName() + "'s energy at " + level);
            }
            if (skill instanceof EnergyChannelSkill channel) {
                assertEquals(channel.getBaseEnergy(level), channel.getEnergy(level), skill.getName() + "'s energy at " + level);
            }
        }
    }

    private static void assertNeverRises(Skill skill, String what, IntToDoubleFunction value) {
        double previous = Double.MAX_VALUE;
        for (int level = 1; level <= skill.getMaxLevel(); level++) {
            final double current = value.applyAsDouble(level);
            assertTrue(current >= 0, skill.getName() + "'s " + what + " is negative at level " + level);
            assertTrue(current <= previous, skill.getName() + "'s " + what + " rises at level " + level);
            previous = current;
        }
    }

    private void collectMissingKeys(Component component, List<String> missing) {
        if (component instanceof TranslatableComponent translatable) {
            if (translatable.key().startsWith("champions.") && !english.containsKey(translatable.key())) {
                missing.add(translatable.key());
            }
            translatable.arguments().forEach(argument -> collectMissingKeys(argument.asComponent(), missing));
        }
        component.children().forEach(child -> collectMissingKeys(child, missing));
    }
}
