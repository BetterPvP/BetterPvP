package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Toggles whether the executor ignores private messages from a player.
 */
@Singleton
public class IgnoreCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);

    @Inject
    public IgnoreCommand(ClientManager clientManager) {
        super(clientManager, "ignore", "core.command.ignore.description");
        playerOnly(this::run, target);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Client client = input.client();
        final String targetName = input.get(this.target);
        clientManager.search().offline(targetName).thenAcceptAsync(targetOptional -> {
            if (targetOptional.isEmpty()) {
                UtilMessage.message(player, "core.prefix.ignore", "core.command.ignore.player_not_found",
                        Component.text(targetName, NamedTextColor.YELLOW));
                return;
            }
            final Client target = targetOptional.get();
            if (client.getIgnores().contains(target.getUniqueId())) {
                clientManager.removeIgnore(client, target);
                UtilMessage.message(player, "core.prefix.ignore", "core.command.ignore.remove.success",
                        Component.text(target.getName(), NamedTextColor.YELLOW));
                return;
            }
            clientManager.saveIgnore(client, target);
            UtilMessage.message(player, "core.prefix.ignore", "core.command.ignore.add.success",
                    Component.text(target.getName(), NamedTextColor.YELLOW));
        });
    }
}
