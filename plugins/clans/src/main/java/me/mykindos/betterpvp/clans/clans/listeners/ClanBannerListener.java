package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.events.ClanBannerUpdateEvent;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;

@Singleton
public class ClanBannerListener extends ClanListener {

    private final ClanWriter writer;

    @Inject
    ClanBannerListener(ClanManager clanManager, ClientManager clientManager, ClanWriter writer) {
        super(clanManager, clientManager);
        this.writer = writer;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSave(ClanBannerUpdateEvent event) {
        writer.setBanner(event.getClan());
    }
}
