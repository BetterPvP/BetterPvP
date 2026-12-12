package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilSound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public class BroadcastCommand extends Command implements IConsoleCommand {

    private final ClientManager clientManager;
    private final IFilterService filterService;

    @Inject
    BroadcastCommand(ClientManager clientManager, IFilterService filterService) {
        this.clientManager = clientManager;
        this.filterService = filterService;
        aliases.add("bc");
    }

    @Override
    public String getName() {
        return "broadcast";
    }

    @Override
    public String getDescription() {
        return "core.command.broadcast.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        execute(player, args);
    }

    @Override
    public void execute(CommandSender sender, String[] args) {

        if(args.length == 0) {
            UtilMessage.message(sender, "core.prefix.core", "core.command.broadcast.message_required");
            return;
        }
        Component message;
        if (sender instanceof Player player) {
            Client client = clientManager.search(player).online(player);
            message = Component.empty().append(client.getRank().getPlayerNameMouseOver(player.getName()).decorate(TextDecoration.BOLD))
                    .append(Translations.component("core.command.broadcast.player_message",
                            Component.text(String.join(" ", args), NamedTextColor.RED)));
        } else {
            message = Translations.component("core.command.broadcast.server_message",
                    Translations.component("core.command.broadcast.server_label").color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD),
                    Component.text(String.join(" ", args), NamedTextColor.RED));
        }

        filterService.filterMessage(message).thenAcceptAsync(filteredMessage -> {
            for (Player playerToSend : Bukkit.getOnlinePlayers()) {
                UtilMessage.message(playerToSend, filteredMessage);
                UtilSound.playSound(playerToSend, Sound.BLOCK_NOTE_BLOCK_BELL, 1.0f, 1.0f, true);
            }
        });


    }

}
