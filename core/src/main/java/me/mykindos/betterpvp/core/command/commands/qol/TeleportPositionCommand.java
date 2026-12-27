package me.mykindos.betterpvp.core.command.commands.qol;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.FinePositionResolver;
import io.papermc.paper.math.FinePosition;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Teleports the executor to coordinates, where {@code ~} is relative to where they stand.
 */
@Singleton
public class TeleportPositionCommand extends BrigadierCommand {

    private final CommandArgument<FinePositionResolver> position = CommandArgument.of("position", ArgumentTypes::finePosition);

    @Inject
    public TeleportPositionCommand(ClientManager clientManager) {
        super(clientManager, "teleportposition", "core.command.teleport-position.description");
        getAliases().add("tppos");
        playerOnly(this::run, position);
    }

    private void run(PlayerInput input) throws CommandSyntaxException {
        final Player player = input.player();
        final FinePosition position = input.get(this.position)
                .resolve(input.context().getSource());
        final Location location = player.getLocation().set(position.x(), position.y(), position.z());
        player.teleport(location);
        UtilMessage.message(player, "core.prefix.teleport", "core.command.teleportposition.success",
                Component.text(location.getX(), NamedTextColor.GREEN),
                Component.text(location.getY(), NamedTextColor.GREEN),
                Component.text(location.getZ(), NamedTextColor.GREEN));
    }
}
