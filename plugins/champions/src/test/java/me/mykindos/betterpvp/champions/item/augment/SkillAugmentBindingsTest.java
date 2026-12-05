package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsBindingsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The launch catalogue against what the game binds, on Champions' real graph: every behaviour override augment has
 * its behaviour, every behaviour is for an augment, every named skill exists, and every value a behaviour reads is
 * one its augment has. None of these fail loudly in game: an unbound override is quietly unobtainable, a misspelt skill
 * name quietly applies to nothing, and a misnamed value only throws when a player uses the skill.
 */
@DisplayName("The launch augment catalogue against the bound behaviour")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SkillAugmentBindingsTest {

    private PluginHarness<Champions, ChampionsBindingsComponent> harness;
    private final Map<String, SkillAugment> catalogue = new LinkedHashMap<>();
    private Set<SkillOverride> overrides;
    private List<Skill> skills;
    private final Map<Skill, SkillInteractionBinding> ownBehaviour = new HashMap<>();
    private Player player;

    @BeforeAll
    void boot() {
        harness = ChampionsHarness.bootBindings();
        SkillAugments.launch().forEach(augment -> catalogue.put(augment.getId(), augment));
        overrides = harness.getComponent().skillOverrides();
        final ChampionsSkillManager manager = harness.getComponent().skillManager();
        manager.loadSkills();
        skills = new ArrayList<>(manager.getObjects().values());
        for (SkillInteraction<?> interaction : harness.getComponent().skillInteractions()) {
            ownBehaviour.put(interaction.getSkill(), interaction);
        }
        player = harness.join("AugmentTester");
    }

    @AfterAll
    void stop() {
        harness.close();
    }

    @Test
    @DisplayName("binds a behaviour for every behaviour override augment")
    void everyOverrideAugmentIsBound() {
        final Set<String> bound = overrides.stream()
                .map(override -> SkillAugment.normaliseId(override.getAugmentId()))
                .collect(Collectors.toSet());
        final List<String> unbound = catalogue.values().stream()
                .filter(augment -> augment.getKind().isOverride())
                .map(SkillAugment::getId)
                .filter(id -> !bound.contains(id))
                .toList();
        assertEquals(List.of(), unbound, "Behaviour override augments with no SkillOverride bound");
    }

    @Test
    @DisplayName("binds behaviour only for behaviour override augments in the catalogue")
    void everyBindingIsForAnOverrideAugment() {
        final List<String> strays = new ArrayList<>();
        for (SkillOverride override : overrides) {
            final SkillAugment augment = catalogue.get(SkillAugment.normaliseId(override.getAugmentId()));
            if (augment == null) {
                strays.add(override + " is for no augment in the catalogue");
            } else if (!augment.getKind().isOverride()) {
                strays.add(override + " is for " + augment.getKind() + " augment " + augment.getId());
            }
        }
        assertEquals(List.of(), strays);
    }

    @Test
    @DisplayName("names a real skill of the augment's role and slot, for every skill-specific augment")
    void everyNamedSkillExists() {
        final List<String> missing = new ArrayList<>();
        for (SkillAugment augment : catalogue.values()) {
            if (augment.getTarget() != AugmentTarget.SKILL) {
                continue;
            }
            final List<String> names = new ArrayList<>();
            names.add(augment.getSkillName());
            names.addAll(augment.getAlternativeSkillNames());
            for (String name : names) {
                final List<Skill> named = skills.stream()
                        .filter(skill -> skill.getName().equalsIgnoreCase(name))
                        .filter(skill -> skill.getClassType() == augment.getSkillRole())
                        .filter(skill -> skill.getType() == augment.getSkillType())
                        .toList();
                if (named.size() != 1) {
                    missing.add(augment.getId() + " names " + augment.getSkillRole() + " " + augment.getSkillType()
                            + " skill \"" + name + "\", which matches " + named);
                }
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    @DisplayName("lets every bound behaviour change at least one skill its augment applies to")
    void everyBindingChangesASkill() {
        final List<String> idle = new ArrayList<>();
        for (SkillOverride override : overrides) {
            final SkillAugment augment = catalogue.get(SkillAugment.normaliseId(override.getAugmentId()));
            if (augment != null && changedSkills(override, augment).isEmpty()) {
                idle.add(override + " targets no skill " + augment.getId() + " applies to");
            }
        }
        assertEquals(List.of(), idle);
    }

    /**
     * Builds each behaviour, and asks it for every stat, for each skill it changes at each of its augment's tiers. A
     * value read by name that the augment doesn't have throws here rather than when a player uses the skill. Values
     * a behaviour only reads while it runs aren't reached.
     */
    @Test
    @DisplayName("builds every bound behaviour and its stat changes from values its augment has")
    void everyValueReadExists() {
        final List<String> failures = new ArrayList<>();
        for (SkillOverride override : overrides) {
            final SkillAugment augment = catalogue.get(SkillAugment.normaliseId(override.getAugmentId()));
            if (augment == null) {
                continue;
            }
            for (Skill skill : changedSkills(override, augment)) {
                for (int tier = 1; tier <= augment.getTiers(); tier++) {
                    final SkillAugmentTier augmentTier = new SkillAugmentTier(augment, tier,
                            mock(AugmentItemTypes.class));
                    final String where = augment.getId() + " " + SkillAugment.numeral(tier) + " on " + skill.getName();
                    try {
                        override.replace(ownBehaviourOf(skill), augmentTier);
                    } catch (RuntimeException ex) {
                        failures.add(where + " can't be built: " + ex);
                    }
                    for (SkillStat stat : SkillStat.values()) {
                        try {
                            override.stat(player, skill, stat, augmentTier);
                        } catch (RuntimeException ex) {
                            failures.add(where + " can't change " + stat + ": " + ex);
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), failures);
    }

    /** The skills both the augment applies to and the behaviour can change. */
    private List<Skill> changedSkills(SkillOverride override, SkillAugment augment) {
        return skills.stream().filter(augment::appliesTo).filter(override::targets).toList();
    }

    /** The skill's own behaviour on the interaction system, or a stand-in for a skill that isn't on it yet. */
    private SkillInteractionBinding ownBehaviourOf(Skill skill) {
        return ownBehaviour.computeIfAbsent(skill, key -> {
            final SkillInteractionBinding standIn = mock(SkillInteractionBinding.class);
            when(standIn.getSkill()).thenReturn(key);
            return standIn;
        });
    }
}
