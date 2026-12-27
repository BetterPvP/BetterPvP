package me.mykindos.betterpvp.core.command.commands.qol;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Teleports the executor to a player, or one player to another.
 */
@Singleton
public class TeleportCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);
    private final CommandArgument<String> destination = CommandArgument.of("destination", BPvPArgumentTypes::playerName);

    @Inject
    public TeleportCommand(ClientManager clientManager) {
        super(clientManager, "teleport", "core.command.teleport.description");
        getAliases().add("tp");
        playerOnly(this::teleportSelf, target);
        anySender(this::teleportTarget, target, destination);
    }

    private void teleportSelf(PlayerInput input) {
        final Player player = input.player();
        final Player target = Bukkit.getPlayer(input.get(this.target));
        if (target != null) {
            player.teleport(target.getLocation());
        }
    }

    private void teleportTarget(CommandInput input) {
        final Player from = Bukkit.getPlayer(input.get(target));
        final Player to = Bukkit.getPlayer(input.get(destination));
        if (from != null && to != null) {
            from.teleport(to.getLocation());
        }
    }
}
