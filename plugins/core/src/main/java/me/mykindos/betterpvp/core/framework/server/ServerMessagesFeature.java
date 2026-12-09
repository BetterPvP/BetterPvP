package me.mykindos.betterpvp.core.framework.server;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.server.events.ServerMessageReceivedEvent;

/**
 * Hearing the messages servers send each other over the bus, each raised here as a {@link ServerMessageReceivedEvent}.
 */
public final class ServerMessagesFeature extends BaseFeature {

    @Inject
    ServerMessagesFeature(BusCrossServerMessageService busCrossServerMessageService) {
        listen(busCrossServerMessageService);
    }
}
