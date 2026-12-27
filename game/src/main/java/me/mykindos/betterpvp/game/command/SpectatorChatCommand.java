package me.mykindos.betterpvp.game.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Sends one message to spectator chat, or toggles the executor's chat channel between spectator and server. Only
 * spectators can use it.
 */
@Singleton
public class SpectatorChatCommand extends BrigadierCommand {

    private final CommandArgument<String> message = CommandArgument.of("message", StringArgumentType::greedyString);

    private final PlayerController playerController;

    @Inject
    public SpectatorChatCommand(ClientManager clientManager, PlayerController playerController) {
        super(clientManager, "spectatorchat", "game.command.spectator-chat.description");
        this.playerController = playerController;
        getAliases().add("specchat");
        playerOnly(this::toggle);
        playerOnly(this::send, message);
    }

    private void toggle(PlayerInput input) {
        final Player player = input.player();
        if (isSpectating(player)) {
            final Gamer gamer = input.client().getGamer();
            gamer.setChatChannel(gamer.getChatChannel().equals(playerController.getSpectatorChatChannel())
                    ? ChatChannel.SERVER : ChatChannel.SPECTATOR);
        }
    }

    private void send(PlayerInput input) {
        final Player player = input.player();
        if (isSpectating(player)) {
            UtilServer.callEventAsync(JavaPlugin.getPlugin(GamePlugin.class), new ChatSentEvent(player,
                    playerController.getSpectatorChatChannel(), Component.text(UtilFormat.spoofNameForLunar(player.getName()) + ": "),
                    Component.text(input.get(message))));
        }
    }

    private boolean isSpectating(Player player) {
        if (!playerController.getParticipant(player).isSpectating()) {
            UtilMessage.message(player, "core.prefix.game", "game.command.spectatorchat.not-spectating");
            return false;
        }
        return true;
    }
}
