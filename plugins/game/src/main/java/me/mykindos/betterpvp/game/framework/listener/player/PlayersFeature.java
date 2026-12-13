package me.mykindos.betterpvp.game.framework.listener.player;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * What participants and spectators may do: chat, damage, interaction, inventory, location and respawning.
 */
public final class PlayersFeature extends BaseFeature {

    @Inject
    PlayersFeature(ParticipantRespawnHandler participantRespawnHandler,
            ParticipantStateListener participantStateListener,
            PlayerChatListener playerChatListener,
            PlayerControllerListener playerControllerListener,
            PlayerDamageListener playerDamageListener,
            PlayerInteractionListener playerInteractionListener,
            PlayerInventoryListener playerInventoryListener,
            PlayerLocationListener playerLocationListener) {
        listen(participantRespawnHandler, participantStateListener, playerChatListener, playerControllerListener,
                playerDamageListener, playerInteractionListener, playerInventoryListener, playerLocationListener);
    }

}
