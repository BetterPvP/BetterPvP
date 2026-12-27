package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Optional;
import java.util.UUID;
import me.mykindos.betterpvp.core.chat.network.PrivateMessages;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.punishments.PunishmentTypes;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Sends a private message to whoever the executor last messaged or heard from.
 */
@Singleton
public class ReplyCommand extends BrigadierCommand {

    private final CommandArgument<String> message = CommandArgument.of("message", StringArgumentType::greedyString);

    private final PrivateMessages privateMessages;

    @Inject
    public ReplyCommand(ClientManager clientManager, PrivateMessages privateMessages) {
        super(clientManager, "reply", "core.command.reply.description");
        this.privateMessages = privateMessages;
        getAliases().add("r");
        playerOnly(this::run, message);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Client client = input.client();
        if (client.hasPunishment(PunishmentTypes.MUTE)) {
            UtilMessage.message(player, "core.prefix.command", "core.command.reply.muted");
            return;
        }
        final Optional<UUID> lastMessaged = client.getProperty(ClientProperty.LAST_MESSAGED.name());
        if (lastMessaged.isEmpty()) {
            UtilMessage.message(player, "core.prefix.command", "core.command.reply.no_target");
            return;
        }
        final String message = input.get(this.message);
        privateMessages.sendTo(player, client, lastMessaged.get(), message).thenAccept(result -> {
            if (result.getOutcome() == PrivateMessages.Outcome.IGNORING) {
                UtilMessage.message(player, "core.prefix.command", "core.command.reply.ignored",
                        Component.text(result.getTargetName(), NamedTextColor.YELLOW));
            } else if (result.getOutcome() != PrivateMessages.Outcome.DELIVERED) {
                UtilMessage.message(player, "core.prefix.command", "core.command.reply.player_not_found");
            }
        });
    }
}
