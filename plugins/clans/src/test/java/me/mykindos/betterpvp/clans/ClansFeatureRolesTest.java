package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.core.framework.feature.FeatureRoleDoc;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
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
 * The servers each Clans feature runs on. Changing where a feature runs changes this table.
 */
class ClansFeatureRolesTest {

    private static final Set<String> EVERYWHERE = Set.of("BattleFatigueFeature", "CampHallFeature",
            "CampSettlersFeature", "CampUpgradesFeature", "CampsFeature", "ChampionsRewardFeature", "ClaimsFeature",
            "ClanAuctionsFeature", "ClanBankFeature", "ClanCommandsFeature", "ClanCoreCrystalFeature",
            "ClanDisplayFeature", "ClanEnergyFeature", "ClanFarmingFeature", "ClanInsuranceFeature",
            "ClanLeaderboardFeature", "ClanLifecycleFeature", "ClanMailboxFeature", "ClanQuestsFeature",
            "ClanTipsFeature", "ClanTransportFeature", "ClanWritingFeature", "ClanZonesFeature", "ClansAdminFeature",
            "ClansCannonFeature", "ClansChampionsFeature", "ClansCombatFeature", "ClansItemsFeature",
            "ClansSceneFeature", "ClansSettingsFeature", "ClansWorldContentFeature", "ExplosionFeature", "MapFeature",
            "MapIconsFeature", "PersonalOreViewFeature", "PillageFeature", "ProgressionFeature", "ProtectionFeature",
            "ResourceNodesFeature", "SpawnCannonFeature", "TerrainFeature", "TrainingMineFeature",
            "TreeRespawnFeature", "VoidWorldFeature", "WhatsNewFeature", "WorldRulesFeature");

    /**
     * Ships and voyages run where there are docks, so dungeon and event servers never prepare an ocean. Only camp
     * servers limit players by the camps they hold, and only the all-in-one server routes joining players through the
     * travel hub.
     */
    @Test
    void eachRoleRunsItsClansFeatures() {
        final Map<ServerRole, Set<String>> expected = new EnumMap<>(ServerRole.class);
        for (ServerRole role : ServerRole.values()) {
            final Set<String> features = new HashSet<>(EVERYWHERE);
            if (role != ServerRole.DUNGEON && role != ServerRole.EVENT) {
                features.add("SailingFeature");
                features.add("ShipsFeature");
            }
            if (role == ServerRole.CAMP) {
                features.add("CampServerLimitFeature");
            }
            if (role == ServerRole.ALL) {
                features.add("TravelHubOnJoinFeature");
            }
            expected.put(role, features);
        }

        assertEquals(expected, featuresPerRole(featuresIn(ClansModule.class)));
    }

    @Test
    void docsFeaturesByRoleIsCurrent() {
        FeatureRoleDoc.assertCurrent("Clans", featuresIn(ClansModule.class));
    }

    @Test
    void everyFeatureRegisteringItemsRunsOnEveryRole() {
        assertEquals(Set.of(), itemFeaturesNotOnEveryRole(featuresIn(ClansModule.class)),
                "Items are carried between servers, so a feature registering one needs @RunsOn(ServerRole.ALL)");
    }

    @Test
    void everyClassAClansFeatureRegistersIsASingleton() {
        assertEquals(Set.of(), unscopedRegistrations(featuresIn(ClansModule.class)));
    }

    @Test
    void everyListenerAClansFeatureRegistersHandlesAnEvent() {
        assertEquals(Set.of(), listenersWithoutHandlers(featuresIn(ClansModule.class)));
    }

    @Test
    void noClansDeclarationSpellsOutEveryRole() {
        assertEquals(Set.of(), everyRoleSpelledOut("me.mykindos.betterpvp.clans"));
    }

    @Test
    void onlyClansFeaturesCarryPluginAdapters() {
        assertEquals(Set.of(), adaptersOffFeatures("me.mykindos.betterpvp.clans"));
    }

    @Test
    void noClansConfigIsNamedLikeOneOfCores() {
        assertEquals(Set.of(), configsNamedLikeCores("me.mykindos.betterpvp.clans"));
    }
}
