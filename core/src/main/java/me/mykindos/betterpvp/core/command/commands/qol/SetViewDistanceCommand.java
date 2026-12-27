package me.mykindos.betterpvp.core.command.commands.qol;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Sets the view and simulation distance of the executor's world, from 3 to 32 chunks.
 */
@Singleton
public class SetViewDistanceCommand extends BrigadierCommand {

    private final CommandArgument<Integer> distance = CommandArgument.of("distance", () -> IntegerArgumentType.integer(3, 32));

    @Inject
    public SetViewDistanceCommand(ClientManager clientManager) {
        super(clientManager, "setviewdistance", "core.command.set-view-distance.description");
        playerOnly(this::run, distance);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final int distance = input.get(this.distance);
        player.getWorld().setViewDistance(distance);
        player.getWorld().setSimulationDistance(distance);
        UtilMessage.message(player, "core.prefix.command", "core.command.setviewdistance.success",
                Component.text(distance, NamedTextColor.YELLOW));
    }
}
