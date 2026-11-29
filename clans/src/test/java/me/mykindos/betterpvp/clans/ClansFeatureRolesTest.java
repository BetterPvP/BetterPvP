package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.featuresIn;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.featuresPerRole;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The servers each Clans feature runs on. Changing where a feature runs changes this table.
 */
class ClansFeatureRolesTest {

    private static final Set<String> EVERYWHERE = Set.of("AldenmarkFeature", "ClanAuctionsFeature",
            "ClanDisplayFeature", "ClanQuestsFeature", "ClanTipsFeature", "ClansCombatFeature", "ClansItemsFeature",
            "ExplosionFeature", "MapFeature", "MapIconsFeature", "PersonalOreViewFeature", "PropsFeature",
            "ProtectionFeature", "ResidentsFeature", "ResourceNodeContentFeature", "ResourceNodesFeature",
            "SailingFeature", "ShipHelmsFeature", "ShipsFeature", "SpawnFeature", "TerrainFeature",
            "TerrainZonesFeature", "TrainingMineFeature", "WhatsNewFeature", "WorldRulesFeature");

    @Test
    void everyFeatureRunsEverywhere() {
        final Map<ServerRole, Set<String>> expected = new EnumMap<>(ServerRole.class);
        for (ServerRole role : ServerRole.values()) {
            expected.put(role, EVERYWHERE);
        }

        assertEquals(expected, featuresPerRole(featuresIn(ClansModule.class)));
    }

}
