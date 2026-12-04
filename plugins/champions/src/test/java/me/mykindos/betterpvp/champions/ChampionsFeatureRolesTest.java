package me.mykindos.betterpvp.champions;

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
 * The servers each Champions feature runs on. Changing where a feature runs changes this table.
 */
class ChampionsFeatureRolesTest {

    private static final Set<String> ALL = Set.of("AchievementsFeature", "AdminFeature", "ArmorFeature", "AugmentsFeature",
            "BuildsFeature", "CombatFeature", "KatanaFeature", "LegendsFeature", "RolesFeature", "SettingsFeature",
            "SkillsFeature", "StatsFeature", "SuppliesFeature", "TipsFeature", "WeaponsFeature");

    @Test
    void everyFeatureRunsEverywhere() {
        final Map<ServerRole, Set<String>> expected = new EnumMap<>(ServerRole.class);
        for (ServerRole role : ServerRole.values()) {
            expected.put(role, ALL);
        }

        assertEquals(expected, featuresPerRole(featuresIn(ChampionsModule.class)));
    }

    @Test
    void docsFeaturesByRoleIsCurrent() {
        FeatureRoleDoc.assertCurrent("Champions", featuresIn(ChampionsModule.class));
    }

    @Test
    void everyFeatureRegisteringItemsRunsOnEveryRole() {
        assertEquals(Set.of(), itemFeaturesNotOnEveryRole(featuresIn(ChampionsModule.class)),
                "Items are carried between servers, so a feature registering one needs @RunsOn(ServerRole.ALL)");
    }

    @Test
    void everyClassAChampionsFeatureRegistersIsASingleton() {
        assertEquals(Set.of(), unscopedRegistrations(featuresIn(ChampionsModule.class)));
    }

    @Test
    void noChampionsDeclarationSpellsOutEveryRole() {
        assertEquals(Set.of(), everyRoleSpelledOut("me.mykindos.betterpvp.champions"));
    }

    @Test
    void everyListenerAChampionsFeatureRegistersHandlesAnEvent() {
        assertEquals(Set.of(), listenersWithoutHandlers(featuresIn(ChampionsModule.class)));
    }

    @Test
    void onlyChampionsFeaturesCarryPluginAdapters() {
        assertEquals(Set.of(), adaptersOffFeatures("me.mykindos.betterpvp.champions"));
    }

    @Test
    void noChampionsConfigIsNamedLikeOneOfCores() {
        assertEquals(Set.of(), configsNamedLikeCores("me.mykindos.betterpvp.champions"));
    }
}
