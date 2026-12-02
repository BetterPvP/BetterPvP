package me.mykindos.betterpvp.clans.world.camp.upgrade;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The upgrades a camp can build, from the build queue to the tally board.
 */
public final class CampUpgradesFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    CampUpgradesFeature(BuildQueue buildQueue, CampLedger campLedger, CasualtyBoard casualtyBoard,
                        CrewReport crewReport, DeputySteward deputySteward, FeastTable feastTable,
                        GreatBell greatBell, Harbourmaster harbourmaster, InfirmaryCot infirmaryCot,
                        ItemFinder itemFinder, JobBoard jobBoard, MusterRoll musterRoll, RankLockbox rankLockbox,
                        RemoteAccess remoteAccess, RivalBoard rivalBoard, SecondDoor secondDoor,
                        SortingTable sortingTable, StandingOrders standingOrders, SupplyCrate supplyCrate,
                        SurveyorsTable surveyorsTable, TallyBoard tallyBoard) {
        this.listeners = List.of(buildQueue, campLedger, casualtyBoard, crewReport, deputySteward, feastTable,
                                 greatBell, harbourmaster, infirmaryCot, itemFinder, jobBoard, musterRoll,
                                 rankLockbox, remoteAccess, rivalBoard, secondDoor, sortingTable, standingOrders,
                                 supplyCrate, surveyorsTable, tallyBoard);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
