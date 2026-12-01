package me.mykindos.betterpvp.core.command.commands.qol;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Quick commands for moving and fixing up players and worlds: teleporting in its four forms, centring on a block,
 * healing, clearing inventories, changing game mode and view distance, and managing the server's worlds.
 */
public final class QualityOfLifeCommandsFeature implements Feature {

    private final List<Command> commands;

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
        this.commands = List.of(centerSelfCommand, clearCommand, gamemodeCommand, healCommand, setViewDistanceCommand,
                teleportCommand, teleportHereCommand, teleportPositionCommand, teleportWorldCommand, worldCommand);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
