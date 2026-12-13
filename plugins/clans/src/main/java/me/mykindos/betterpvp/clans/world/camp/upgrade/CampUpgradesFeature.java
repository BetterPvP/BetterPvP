package me.mykindos.betterpvp.clans.world.camp.upgrade;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The upgrades a camp can build, from the build queue to the tally board.
 */
public final class CampUpgradesFeature extends BaseFeature {

    @Inject
    CampUpgradesFeature(BuildQueue buildQueue, CampLedger campLedger, CasualtyBoard casualtyBoard,
                        CrewReport crewReport, DeputySteward deputySteward, FeastTable feastTable,
                        GreatBell greatBell, Harbourmaster harbourmaster, InfirmaryCot infirmaryCot,
                        ItemFinder itemFinder, JobBoard jobBoard, MusterRoll musterRoll, RankLockbox rankLockbox,
                        RemoteAccess remoteAccess, RivalBoard rivalBoard, SecondDoor secondDoor,
                        SortingTable sortingTable, StandingOrders standingOrders, SupplyCrate supplyCrate,
                        SurveyorsTable surveyorsTable, TallyBoard tallyBoard) {
        // The rest declare their upgrade when built, so taking them is all they need
        listen(buildQueue, campLedger, casualtyBoard, deputySteward, infirmaryCot, rankLockbox, secondDoor, supplyCrate,
                surveyorsTable);
        tick(standingOrders);
    }
}
