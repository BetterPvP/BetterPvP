package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import me.mykindos.betterpvp.core.chat.network.PrivateMessages;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.punishments.PunishmentTypes;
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
 * Sends a private message to a player, unless the executor is muted.
 */
@Singleton
public class MessageCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);
    private final CommandArgument<String> message = CommandArgument.of("message", StringArgumentType::greedyString);

    private final PrivateMessages privateMessages;

    @Inject
    public MessageCommand(ClientManager clientManager, PrivateMessages privateMessages) {
        super(clientManager, "message", "core.command.message.description");
        this.privateMessages = privateMessages;
        getAliases().addAll(List.of("m", "msg", "tell", "whisper", "w"));
        playerOnly(this::run, target, message);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Client client = input.client();
        if (client.hasPunishment(PunishmentTypes.MUTE)) {
            UtilMessage.message(player, "core.prefix.command", "core.command.message.muted");
            return;
        }
        final String targetName = input.get(target);
        final String message = input.get(this.message);
        privateMessages.send(player, client, targetName, message).thenAccept(result -> {
            switch (result.getOutcome()) {
                case NOT_FOUND -> UtilMessage.message(player, "core.prefix.command", "core.command.message.player_not_found");
                case SELF -> UtilMessage.message(player, "core.prefix.command", "core.command.message.self");
                case IGNORING -> UtilMessage.message(player, "core.prefix.command", "core.command.message.ignored",
                        Component.text(result.getTargetName(), NamedTextColor.YELLOW));
                case DELIVERED -> {
                    // PrivateMessages already showed the message to both players
                }
            }
        });
    }
}
