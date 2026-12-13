package me.mykindos.betterpvp.core.command.commands.qol;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Quick commands for moving and fixing up players and worlds: teleporting in its four forms, centring on a block,
 * healing, clearing inventories, changing game mode and view distance, and managing the server's worlds.
 */
public final class QualityOfLifeCommandsFeature extends BaseFeature {

    @Inject
    QualityOfLifeCommandsFeature(CenterSelfCommand centerSelfCommand,
            ClearCommand clearCommand,
            GamemodeCommand gamemodeCommand,
            HealCommand healCommand,
            SetViewDistanceCommand setViewDistanceCommand,
            TeleportCommand teleportCommand,
            TeleportHereCommand teleportHereCommand,
            TeleportPositionCommand teleportPositionCommand,
            TeleportWorldCommand teleportWorldCommand,
            WorldCommand worldCommand) {
        command(centerSelfCommand, clearCommand, gamemodeCommand, healCommand, setViewDistanceCommand,
                teleportCommand, teleportHereCommand, teleportPositionCommand, teleportWorldCommand, worldCommand);
    }
}
