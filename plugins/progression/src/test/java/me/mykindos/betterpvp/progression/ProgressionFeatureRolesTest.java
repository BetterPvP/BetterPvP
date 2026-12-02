package me.mykindos.betterpvp.progression;

import me.mykindos.betterpvp.core.framework.feature.FeatureRoleDoc;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.adaptersOffFeatures;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.configsNamedLikeCores;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.everyRoleSpelledOut;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.featuresIn;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.featuresPerRole;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.itemFeaturesNotOnEveryRole;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.listenersWithoutHandlers;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.unscopedRegistrations;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The servers each Progression feature runs on. Changing where a feature runs changes this table.
 */
class ProgressionFeatureRolesTest {

    private static final Set<String> ALL = Set.of("BoostersFeature", "FishingFeature", "FishingSkillsFeature",
            "MiningFeature", "MiningSkillsFeature", "ProgressionFeature", "WoodcuttingFeature",
            "WoodcuttingSkillsFeature");

    @Test
    void everyFeatureRunsEverywhere() {
        final Map<ServerRole, Set<String>> expected = new EnumMap<>(ServerRole.class);
        for (ServerRole role : ServerRole.values()) {
            expected.put(role, ALL);
        }

        assertEquals(expected, featuresPerRole(featuresIn(ProgressionModule.class)));
    }

    @Test
    void docsFeaturesByRoleIsCurrent() {
        FeatureRoleDoc.assertCurrent("Progression", featuresIn(ProgressionModule.class));
    }

    @Test
    void everyFeatureRegisteringItemsRunsOnEveryRole() {
        assertEquals(Set.of(), itemFeaturesNotOnEveryRole(featuresIn(ProgressionModule.class)),
                "Items are carried between servers, so a feature registering one needs @RunsOn(ServerRole.ALL)");
    }

    @Test
    void everyClassAProgressionFeatureRegistersIsASingleton() {
        assertEquals(Set.of(), unscopedRegistrations(featuresIn(ProgressionModule.class)));
    }

    @Test
    void noProgressionDeclarationSpellsOutEveryRole() {
        assertEquals(Set.of(), everyRoleSpelledOut("me.mykindos.betterpvp.progression"));
    }

    @Test
    void everyListenerAProgressionFeatureRegistersHandlesAnEvent() {
        assertEquals(Set.of(), listenersWithoutHandlers(featuresIn(ProgressionModule.class)));
    }

    @Test
    void onlyProgressionFeaturesCarryPluginAdapters() {
        assertEquals(Set.of(), adaptersOffFeatures("me.mykindos.betterpvp.progression"));
    }

    @Test
    void noProgressionConfigIsNamedLikeOneOfCores() {
        assertEquals(Set.of(), configsNamedLikeCores("me.mykindos.betterpvp.progression"));
    }
}
