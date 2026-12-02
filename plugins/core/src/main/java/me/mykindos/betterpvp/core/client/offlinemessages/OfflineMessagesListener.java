package me.mykindos.betterpvp.core.client.offlinemessages;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

@Singleton
public class OfflineMessagesListener implements Listener {
    private final OfflineMessagesHandler offlineMessagesHandler;

    @Inject
    OfflineMessagesListener(OfflineMessagesHandler offlineMessagesHandler) {
        this.offlineMessagesHandler = offlineMessagesHandler;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClientLogin(ClientJoinEvent event) {
        offlineMessagesHandler.onLogin(event.getClient(), event.getPlayer());

    }



}
