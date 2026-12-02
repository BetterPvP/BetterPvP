package me.mykindos.betterpvp.game.framework.listener.player;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * What participants and spectators may do: chat, damage, interaction, inventory, location and respawning.
 */
public final class PlayersFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    PlayersFeature(ParticipantRespawnHandler participantRespawnHandler,
            ParticipantStateListener participantStateListener,
            PlayerChatListener playerChatListener,
            PlayerControllerListener playerControllerListener,
            PlayerDamageListener playerDamageListener,
            PlayerInteractionListener playerInteractionListener,
            PlayerInventoryListener playerInventoryListener,
            PlayerLocationListener playerLocationListener) {
        this.listeners = List.of(participantRespawnHandler, participantStateListener, playerChatListener,
                playerControllerListener, playerDamageListener, playerInteractionListener, playerInventoryListener,
                playerLocationListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
