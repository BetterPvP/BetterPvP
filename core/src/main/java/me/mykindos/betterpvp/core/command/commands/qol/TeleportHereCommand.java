package me.mykindos.betterpvp.core.command.commands.qol;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Teleports a player to the executor.
 */
@Singleton
public class TeleportHereCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);

    @Inject
    public TeleportHereCommand(ClientManager clientManager) {
        super(clientManager, "teleporthere", "core.command.teleport-here.description");
        getAliases().add("tphere");
        playerOnly(this::run, target);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Player target = Bukkit.getPlayer(input.get(this.target));
        if (target != null) {
            target.teleport(player.getLocation());
        }
    }
}
