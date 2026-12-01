package me.mykindos.betterpvp.core.client.stats.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.components.clans.events.ClanAddExperienceEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

@Singleton
@BPvPListener
public class ClansStatListener implements Listener {
    private final ClientManager clientManager;

    @Inject
    ClansStatListener(ClientManager clientManager) {
        this.clientManager = clientManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGainClanExperience(ClanAddExperienceEvent event) {
        final StatContainer container = clientManager.search().online(event.getPlayer()).getStatContainer();
        container.incrementStat(ClientStat.CLANS_CLANS_EXPERIENCE, event.getExperience());
    }

}
