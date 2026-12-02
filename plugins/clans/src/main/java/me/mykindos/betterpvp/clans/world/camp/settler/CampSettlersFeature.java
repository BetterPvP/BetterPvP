package me.mykindos.betterpvp.clans.world.camp.settler;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.camp.settler.command.SettlerCommand;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.CampProsperity;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.ProsperityLeaderboard;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.CampRecruitment;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.DockArrivals;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.RecruitConfig;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Settlers: their crews and work, farms and lookouts, prosperity and its leaderboard, recruiting at the dock, and the
 * {@code /settler} admin command.
 */
public final class CampSettlersFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final List<Reloadable> reloadables;
    private final ProsperityLeaderboard prosperityLeaderboard;
    private final CampRecruitment campRecruitment;

    @Inject
    CampSettlersFeature(CrewNotices crewNotices, FarmBonusListener farmBonusListener, LookoutWatch lookoutWatch,
                        CampProsperity campProsperity, CampRecruitment campRecruitment, DockArrivals dockArrivals,
                        SettlerCommand settlerCommand, SettlerConfig settlerConfig, RecruitConfig recruitConfig,
                        ProsperityLeaderboard prosperityLeaderboard) {
        this.listeners = List.of(crewNotices, farmBonusListener, lookoutWatch, campProsperity, dockArrivals);
        this.campRecruitment = campRecruitment;
        this.commands = List.of(settlerCommand);
        this.reloadables = List.of(settlerConfig, recruitConfig);
        this.prosperityLeaderboard = prosperityLeaderboard;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(campRecruitment);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return reloadables;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().leaderboards(prosperityLeaderboard).build();
    }

}
