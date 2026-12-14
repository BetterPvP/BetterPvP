package me.mykindos.betterpvp.game.command;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

@Singleton
public class SpectatorChatCommand extends Command {
    private final PlayerController playerController;
    private final GamePlugin plugin;

    @Inject
    SpectatorChatCommand(PlayerController playerController, GamePlugin plugin) {
        this.playerController = playerController;
        this.plugin = plugin;
        aliases.add("specchat");
    }

    @Override
    public String getName() {
        return "spectatorchat";
    }

    @Override
    public String getDescription() {
        return "game.command.spectator-chat.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (!(playerController.getParticipant(player).isSpectating())) {
            UtilMessage.message(player, "core.prefix.game", "game.command.spectatorchat.not-spectating");
            return;
        }
        final Gamer gamer = client.getGamer();
        if (args.length > 0) {
            UtilServer.callEventAsync(plugin, new ChatSentEvent(player, playerController.getSpectatorChatChannel(), Component.text(UtilFormat.spoofNameForLunar(player.getName()) + ": "),
                    Component.text(String.join(" ", args))));
            return;
        }

        if (gamer.getChatChannel().equals(playerController.getSpectatorChatChannel())) {
            gamer.setChatChannel(ChatChannel.SERVER);
        } else {
            gamer.setChatChannel(ChatChannel.SPECTATOR);
        }
    }
}
