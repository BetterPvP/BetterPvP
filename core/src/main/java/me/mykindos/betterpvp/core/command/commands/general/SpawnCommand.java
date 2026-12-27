package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.events.SpawnTeleportEvent;
import org.bukkit.entity.Player;

/**
 * Teleports the executor to spawn, through the spawn-teleport event so other features can delay or cancel it.
 */
@Singleton
public class SpawnCommand extends BrigadierCommand {

    private final WorldHandler worldHandler;

    @Inject
    public SpawnCommand(ClientManager clientManager, WorldHandler worldHandler) {
        super(clientManager, "spawn", "core.command.spawn.description");
        this.worldHandler = worldHandler;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        UtilServer.callEvent(new SpawnTeleportEvent(player, () -> player.teleport(worldHandler.getSpawnLocation())));
    }
}
