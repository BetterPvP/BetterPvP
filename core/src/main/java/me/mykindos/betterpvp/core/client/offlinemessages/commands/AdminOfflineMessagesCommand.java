package me.mykindos.betterpvp.core.client.offlinemessages.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@Singleton
public class AdminOfflineMessagesCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);

    private final OfflineMessagesHandler offlineMessagesHandler;

    @Inject
    public AdminOfflineMessagesCommand(ClientManager clientManager, OfflineMessagesHandler offlineMessagesHandler) {
        super(clientManager, "adminofflinemessages", "core.command.admin-offline-messages.description");
        this.offlineMessagesHandler = offlineMessagesHandler;
        playerOnly(input -> showMessages(input.player(), input.get(target), OfflineMessagesCommand.period(input)),
                target, OfflineMessagesCommand.NUMBER, OfflineMessagesCommand.UNIT);
    }

    private void showMessages(Player player, String targetName, long period) {
        clientManager.search().offline(targetName).thenAcceptAsync((targetOptional) -> {
            if (targetOptional.isEmpty()) {
                UtilMessage.message(player, "core.prefix.core", "core.command.balance.player_not_found",
                        Component.text(targetName, NamedTextColor.YELLOW));
                return;
            }
            offlineMessagesHandler.showMenuForMessagesForClientAfterTime(player, targetOptional.get(), period);
        });

    }

}
