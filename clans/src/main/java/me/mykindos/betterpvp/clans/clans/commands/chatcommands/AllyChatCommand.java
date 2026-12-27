package me.mykindos.betterpvp.clans.clans.commands.chatcommands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Optional;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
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
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Sends one message to the executor's alliance chat, or toggles their chat channel between alliance and server.
 */
@Singleton
public class AllyChatCommand extends BrigadierCommand {

    private final CommandArgument<String> message = CommandArgument.of("message", StringArgumentType::greedyString);

    private final Clans clans;
    private final ClanManager clanManager;

    @Inject
    public AllyChatCommand(ClientManager clientManager, Clans clans, ClanManager clanManager) {
        super(clientManager, "allychat", "clans.command.ally-chat.description");
        this.clans = clans;
        this.clanManager = clanManager;
        getAliases().add("ac");
        playerOnly(this::toggle);
        playerOnly(this::send, message);
    }

    private void toggle(PlayerInput input) {
        final Player player = input.player();
        final Gamer gamer = input.client().getGamer();
        clan(player).ifPresent(clan -> gamer.setChatChannel(gamer.getChatChannel().equals(clan.getAllianceChatChannel())
                ? ChatChannel.SERVER : ChatChannel.ALLIANCE));
    }

    private void send(PlayerInput input) {
        final Player player = input.player();
        final String message = input.get(this.message);
        clan(player).ifPresent(clan -> UtilServer.callEventAsync(clans, new ChatSentEvent(player, clan.getAllianceChatChannel(),
                Component.text(UtilFormat.spoofNameForLunar(player.getName()) + ": "), Component.text(message))));
    }

    private Optional<Clan> clan(Player player) {
        final Optional<Clan> clan = clanManager.getClanByPlayer(player);
        if (clan.isEmpty()) {
            UtilMessage.message(player, "clans.prefix", "clans.command.ally-chat.no-clan");
        }
        return clan;
    }
}
