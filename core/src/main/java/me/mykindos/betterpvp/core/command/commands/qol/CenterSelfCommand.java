package me.mykindos.betterpvp.core.command.commands.qol;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Moves the executor to the centre of their block, looking down, or level toward a compass direction.
 */
@Singleton
public class CenterSelfCommand extends BrigadierCommand {

    private final CommandArgument<String> direction = CommandArgument.of("direction", StringArgumentType::word)
            .suggests(source -> List.of("NORTH", "SOUTH", "EAST", "WEST").stream());

    @Inject
    public CenterSelfCommand(ClientManager clientManager) {
        super(clientManager, "centerself", "core.command.center-self.description");
        playerOnly(input -> center(input.player(), ""));
        playerOnly(input -> center(input.player(), input.get(direction)), direction);
    }

    private static void center(Player player, String direction) {
        final Location location = player.getLocation().clone().toCenterLocation();
        location.setY(location.getBlockY());
        switch (direction.toUpperCase()) {
            case "NORTH" -> location.setRotation(-180, 0);
            case "SOUTH" -> location.setRotation(0, 0);
            case "EAST" -> location.setRotation(-90, 0);
            case "WEST" -> location.setRotation(90, 0);
            default -> location.setRotation(0, 90);
        }
        player.teleport(location);
    }
}
