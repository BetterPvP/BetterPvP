package me.mykindos.betterpvp.core.framework.statusbar;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

@Singleton
public class StatusBarListener implements Listener {

    private final StatusBarController controller;

    @Inject
    StatusBarListener(StatusBarController controller) {
        this.controller = controller;
    }

    @EventHandler
    public void onJoin(ClientJoinEvent event) {
        final Gamer gamer = event.getClient().getGamer();
        controller.setup(gamer);
    }
}
