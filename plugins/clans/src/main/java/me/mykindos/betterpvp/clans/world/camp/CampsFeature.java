package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.camp.protection.CampProtectionListener;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceChestDeposit;
import me.mykindos.betterpvp.clans.world.camp.settler.CampProfessions;
import me.mykindos.betterpvp.clans.world.camp.settler.CampSettlers;
import me.mykindos.betterpvp.clans.world.camp.settler.CampTraits;
import me.mykindos.betterpvp.clans.world.camp.structure.UpgradePieces;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Clan camps: opening and closing them, respawning in them, sending out players who lost their place in one, who may
 * do what there, resource chests, and the upgrade pieces each structure shows.
 */
public final class CampsFeature extends BaseFeature {

    // Professions, traits and settlers exist before any camp opens, so a camp can roll its starting crew
    @Inject
    CampsFeature(Camps camps, CampRespawn campRespawn, CampDepartures campDepartures,
                 CampArrivalNotices campArrivalNotices,
                 CampProtectionListener campProtectionListener, ResourceChestDeposit resourceChestDeposit,
                 UpgradePieces upgradePieces, CampConfig campConfig, CampProfessions professions, CampTraits traits,
                 CampSettlers settlers) {
        listen(camps, campRespawn, campDepartures, campArrivalNotices, campProtectionListener, resourceChestDeposit,
                upgradePieces);
        reload(campConfig);
    }

}
