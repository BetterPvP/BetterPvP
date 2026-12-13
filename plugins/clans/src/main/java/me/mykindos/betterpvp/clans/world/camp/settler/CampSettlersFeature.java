package me.mykindos.betterpvp.clans.world.camp.settler;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.camp.settler.command.SettlerCommand;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.CampProsperity;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.ProsperityLeaderboard;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.CampRecruitment;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.DockArrivals;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.RecruitConfig;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Settlers: their crews and work, farms and lookouts, prosperity and its leaderboard, recruiting at the dock, and the
 * {@code /settler} admin command.
 */
public final class CampSettlersFeature extends BaseFeature {

    @Inject
    CampSettlersFeature(CrewNotices crewNotices, FarmBonusListener farmBonusListener, LookoutWatch lookoutWatch,
                        CampProsperity campProsperity, CampRecruitment campRecruitment, DockArrivals dockArrivals,
                        SettlerCommand settlerCommand, SettlerConfig settlerConfig, RecruitConfig recruitConfig,
                        ProsperityLeaderboard prosperityLeaderboard) {
        listen(crewNotices, farmBonusListener, lookoutWatch, campProsperity, dockArrivals);
        tick(campRecruitment);
        command(settlerCommand);
        reload(settlerConfig, recruitConfig);
        provide().leaderboards(prosperityLeaderboard);
    }

}
