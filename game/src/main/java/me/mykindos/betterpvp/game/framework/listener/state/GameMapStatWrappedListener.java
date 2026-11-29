package me.mykindos.betterpvp.game.framework.listener.state;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.stats.events.WrapStatEvent;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapWrapperStat;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

@BPvPListener
@Singleton
@CustomLog
public class GameMapStatWrappedListener implements Listener {
    private final StatManager statManager;
    @Inject
    public GameMapStatWrappedListener(StatManager statManager) {
        this.statManager = statManager;
    }

    @EventHandler(ignoreCancelled = true)
    public void onStatUpdate(WrapStatEvent event) {
        if (event.getStat() instanceof GameTeamMapStat) return;
        if (!event.getStat().wrappingAllowed()) return;
        //already wrap time played and split it into spectate time
        if (ClientStat.TIME_PLAYED.equals(event.getStat())) return;
        final GameTeamMapWrapperStat.GameTeamMapWrapperStatBuilder<?, ?> builder = GameTeamMapWrapperStat.builder()
                .wrappedStat(event.getStat());
        final GameTeamMapWrapperStat wrappedStat = (GameTeamMapWrapperStat) statManager.addGameMapStatElements(event.getId(), builder).build();
        event.setStat(wrappedStat);
    }
}
