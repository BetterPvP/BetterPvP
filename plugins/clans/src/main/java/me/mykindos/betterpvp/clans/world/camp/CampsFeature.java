package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.camp.protection.CampProtectionListener;
import me.mykindos.betterpvp.clans.world.camp.resource.CampResourcesCommand;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceChestDeposit;
import me.mykindos.betterpvp.clans.world.camp.settler.CampSettlers;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Clan camps: opening and closing them, respawning in them, sending out players who lost their place in one, who may
 * do what there, resource chests, and the {@code /campresources} staff command.
 */
public final class CampsFeature extends BaseFeature {

    // Settlers exist before any camp opens, so a camp can roll its starting crew
    @Inject
    CampsFeature(Camps camps, CampRespawn campRespawn, CampDepartures campDepartures,
                 CampArrivalNotices campArrivalNotices,
                 CampProtectionListener campProtectionListener, ResourceChestDeposit resourceChestDeposit,
                 CampResourcesCommand campResourcesCommand,
                 CampConfig campConfig, CampSettlers settlers) {
        listen(camps, campRespawn, campDepartures, campArrivalNotices, campProtectionListener, resourceChestDeposit);
        command(campResourcesCommand);
        reload(campConfig);
    }

}
