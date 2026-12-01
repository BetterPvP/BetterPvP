package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineHuman;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerKickEvent;

import java.util.Arrays;
import java.util.Collection;
import java.util.Objects;

@Singleton
public class KickCommand extends Command implements IConsoleCommand {

    private final ClientManager clientManager;

    @Inject
    KickCommand(ClientManager clientManager) {
        this.clientManager = clientManager;
    }

    @Override
    public String getName() {
        return "kick";
    }

    @Override
    public String getDescription() {
        return "core.command.kick.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        execute(player, args);
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 2) {
            UtilMessage.message(sender, "core.prefix.command", "core.command.kick.usage");
            return;
        }

        final SearchEngineHuman<Client> search = clientManager.search(sender);
        final Collection<Client> matches = search.advancedOnline(args[0]);
        if (matches.size() != 1) {
            return;
        }

        final Client target = matches.iterator().next();
        final Player toKick = Objects.requireNonNull(target.getGamer().getPlayer());
        String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        toKick.kick(Translations.component("core.command.kick.screen",
                Translations.component("core.command.kick.screen_label").color(NamedTextColor.RED),
                Component.text(reason, NamedTextColor.GRAY)), PlayerKickEvent.Cause.KICK_COMMAND);
        UtilMessage.broadcast("core.prefix.command", "core.command.kick.broadcast",
                Component.text(sender.getName(), NamedTextColor.YELLOW),
                Component.text(target.getName(), NamedTextColor.YELLOW),
                Component.text(reason, NamedTextColor.YELLOW));
    }

    @Override
    public Rank getRequiredRank() {
        return Rank.ADMIN;
    }

    @Override
    public String getArgumentType(int argCount) {
        if(argCount == 1){
            return ArgumentType.PLAYER.name();
        }

        return ArgumentType.NONE.name();
    }



}
