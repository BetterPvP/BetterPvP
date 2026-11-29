package me.mykindos.betterpvp.core.resourcepack;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.release.LastMarker;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.network.protocol.ReleaseMessages;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Reads the release again when {@link ReleaseMessages#PACK} says this server's channel has a new one.
 */
@Singleton
@BPvPListener
public class PackReleaseListener implements Listener {

    private final MessageBus bus;
    private final ResourcePackService service;
    private final LastMarker release = new LastMarker();

    @Inject
    public PackReleaseListener(MessageBus bus, ResourcePackService service) {
        this.bus = bus;
        this.service = service;
    }

    @EventHandler
    public void onServerStart(ServerStartEvent event) {
        service.reload();
        bus.subscribe(ReleaseMessages.PACK, notice -> {
            if (service.getChannel().equals(notice.getOrDefault(ReleaseMessages.CHANNEL, "")) && release.moved(notice)) {
                service.reload();
            }
        });
    }
}
