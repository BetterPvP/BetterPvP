package me.mykindos.betterpvp.clans.clans.transport;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.clans.transport.commands.TransportCommand;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The clan travel hub, opened by right-clicking a "Travel Hub" NPC or with {@code /transport}.
 */
public final class ClanTransportFeature extends BaseFeature {

    @Inject
    ClanTransportFeature(TransportListener transportListener, TransportCommand transportCommand) {
        listen(transportListener);
        command(transportCommand);
    }

}
