package me.mykindos.betterpvp.core.framework.server;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.server.events.ServerMessageReceivedEvent;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Hearing the messages servers send each other over the bus, each raised here as a {@link ServerMessageReceivedEvent}.
 */
public final class ServerMessagesFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ServerMessagesFeature(BusCrossServerMessageService busCrossServerMessageService) {
        this.listeners = List.of(busCrossServerMessageService);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
