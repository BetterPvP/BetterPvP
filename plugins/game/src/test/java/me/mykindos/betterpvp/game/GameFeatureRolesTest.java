package me.mykindos.betterpvp.game;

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
 * The servers each Game feature runs on. Game is only installed on minigame servers, which have no network role,
 * so every feature runs everywhere. Changing where a feature runs changes this table.
 */
class GameFeatureRolesTest {

    @Test
    void everyFeatureRunsEverywhere() {
        final Set<String> all = Set.of("CommandsFeature", "GameFlowFeature", "LobbyFeature", "PlayersFeature");
        final Map<ServerRole, Set<String>> expected = new EnumMap<>(ServerRole.class);
        for (ServerRole role : ServerRole.values()) {
            expected.put(role, all);
        }

        assertEquals(expected, featuresPerRole(featuresIn(GameModule.class)));
    }

    @Test
    void docsFeaturesByRoleIsCurrent() {
        FeatureRoleDoc.assertCurrent("Game", featuresIn(GameModule.class));
    }

    @Test
    void everyFeatureRegisteringItemsRunsOnEveryRole() {
        assertEquals(Set.of(), itemFeaturesNotOnEveryRole(featuresIn(GameModule.class)),
                "Items are carried between servers, so a feature registering one needs @RunsOn(ServerRole.ALL)");
    }

    @Test
    void everyClassAGameFeatureRegistersIsASingleton() {
        assertEquals(Set.of(), unscopedRegistrations(featuresIn(GameModule.class)));
    }

    @Test
    void noGameDeclarationSpellsOutEveryRole() {
        assertEquals(Set.of(), everyRoleSpelledOut("me.mykindos.betterpvp.game"));
    }

    @Test
    void everyListenerAGameFeatureRegistersHandlesAnEvent() {
        assertEquals(Set.of(), listenersWithoutHandlers(featuresIn(GameModule.class)));
    }

    @Test
    void onlyGameFeaturesCarryPluginAdapters() {
        assertEquals(Set.of(), adaptersOffFeatures("me.mykindos.betterpvp.game"));
    }

    @Test
    void noGameConfigIsNamedLikeOneOfCores() {
        assertEquals(Set.of(), configsNamedLikeCores("me.mykindos.betterpvp.game"));
    }
}
