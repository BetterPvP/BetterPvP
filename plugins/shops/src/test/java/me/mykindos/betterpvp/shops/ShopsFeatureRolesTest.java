package me.mykindos.betterpvp.shops;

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
 * The servers each Shops feature runs on. Changing where a feature runs changes this table.
 */
class ShopsFeatureRolesTest {

    private static final Set<String> ALL = Set.of("AuctionHouseFeature", "ShopkeeperNpcFeature", "ShopsFeature");

    @Test
    void everyFeatureRunsEverywhere() {
        final Map<ServerRole, Set<String>> expected = new EnumMap<>(ServerRole.class);
        for (ServerRole role : ServerRole.values()) {
            expected.put(role, ALL);
        }

        assertEquals(expected, featuresPerRole(featuresIn(ShopsModule.class)));
    }

    @Test
    void docsFeaturesByRoleIsCurrent() {
        FeatureRoleDoc.assertCurrent("Shops", featuresIn(ShopsModule.class));
    }

    @Test
    void everyFeatureRegisteringItemsRunsOnEveryRole() {
        assertEquals(Set.of(), itemFeaturesNotOnEveryRole(featuresIn(ShopsModule.class)),
                "Items are carried between servers, so a feature registering one needs @RunsOn(ServerRole.ALL)");
    }

    @Test
    void everyClassAShopsFeatureRegistersIsASingleton() {
        assertEquals(Set.of(), unscopedRegistrations(featuresIn(ShopsModule.class)));
    }

    @Test
    void noShopsDeclarationSpellsOutEveryRole() {
        assertEquals(Set.of(), everyRoleSpelledOut("me.mykindos.betterpvp.shops"));
    }

    @Test
    void everyListenerAShopsFeatureRegistersHandlesAnEvent() {
        assertEquals(Set.of(), listenersWithoutHandlers(featuresIn(ShopsModule.class)));
    }

    @Test
    void onlyShopsFeaturesCarryPluginAdapters() {
        assertEquals(Set.of(), adaptersOffFeatures("me.mykindos.betterpvp.shops"));
    }

    @Test
    void noShopsConfigIsNamedLikeOneOfCores() {
        assertEquals(Set.of(), configsNamedLikeCores("me.mykindos.betterpvp.shops"));
    }
}
