package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.channels.IChatChannel;
import me.mykindos.betterpvp.core.chat.channels.StaffChatChannel;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Sends one message to staff chat, or toggles the executor's chat channel between staff and server.
 */
@Singleton
public class StaffChatCommand extends BrigadierCommand {

    private final CommandArgument<String> message = CommandArgument.of("message", StringArgumentType::greedyString);

    private final Core core;
    private final IChatChannel staffChatChannel;

    @Inject
    public StaffChatCommand(ClientManager clientManager, Core core) {
        super(clientManager, "staffchat", "core.command.staff-chat.description");
        this.core = core;
        this.staffChatChannel = new StaffChatChannel(clientManager);
        getAliases().add("sc");
        playerOnly(this::toggle);
        playerOnly(this::send, message);
    }

    private void toggle(PlayerInput input) {
        final Gamer gamer = input.client().getGamer();
        gamer.setChatChannel(gamer.getChatChannel().equals(staffChatChannel) ? ChatChannel.SERVER : ChatChannel.STAFF);
    }

    private void send(PlayerInput input) {
        final Player player = input.player();
        UtilServer.callEventAsync(core, new ChatSentEvent(player, staffChatChannel,
                Component.text(UtilFormat.spoofNameForLunar(player.getName()) + ": "),
                Component.text(input.get(message))));
    }
}
