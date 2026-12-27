package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Collection;
import java.util.Objects;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerKickEvent;

/**
 * Kicks the one online player a name matches, with a reason, and announces it to the server.
 */
@Singleton
public class KickCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);
    private final CommandArgument<String> reason = CommandArgument.of("reason", StringArgumentType::greedyString);

    @Inject
    public KickCommand(ClientManager clientManager) {
        super(clientManager, "kick", "core.command.kick.description");
        anySender(this::run, target, reason);
    }

    private void run(CommandInput input) {
        final CommandSender sender = input.sender();
        final Collection<Client> matches = clientManager.search(sender)
                .advancedOnline(input.get(this.target));
        if (matches.size() != 1) {
            return;
        }
        final Client target = matches.iterator().next();
        final Player toKick = Objects.requireNonNull(target.getGamer().getPlayer());
        final String reason = input.get(this.reason);
        toKick.kick(Translations.component("core.command.kick.screen",
                Translations.component("core.command.kick.screen_label").color(NamedTextColor.RED),
                Component.text(reason, NamedTextColor.GRAY)), PlayerKickEvent.Cause.KICK_COMMAND);
        UtilMessage.broadcast("core.prefix.command", "core.command.kick.broadcast",
                Component.text(sender.getName(), NamedTextColor.YELLOW),
                Component.text(target.getName(), NamedTextColor.YELLOW),
                Component.text(reason, NamedTextColor.YELLOW));
    }
}
