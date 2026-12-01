package me.mykindos.betterpvp.core.command.commands.qol;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Quick commands for moving and fixing up players: teleporting in its four forms, centring on a block, healing,
 * clearing inventories, and changing game mode and view distance.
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
            TeleportWorldCommand teleportWorldCommand) {
        this.commands = List.of(centerSelfCommand, clearCommand, gamemodeCommand, healCommand, setViewDistanceCommand,
                teleportCommand, teleportHereCommand, teleportPositionCommand, teleportWorldCommand);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
