package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator.LocatedPlayer;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/** {@code /find <player>}: the server and proxy a player is on, anywhere on the network. */
@Singleton
@CustomLog
public class FindCommand extends Command implements IConsoleCommand {

    private final PlayerLocator locator;
    private final NetworkCompletions completions;

    @Inject
    public FindCommand(PlayerLocator locator, NetworkCompletions completions) {
        this.locator = locator;
        this.completions = completions;
    }

    @Override
    public String getName() {
        return "find";
    }

    @Override
    public String getDescription() {
        return "core.command.find.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        execute(player, args);
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length != 1) {
            UtilMessage.message(sender, "core.prefix.command", "core.command.find.usage");
            return;
        }

        final String name = args[0];
        locator.locate().whenComplete((online, error) -> {
            if (error != null) {
                log.warn("Could not ask the network where {} is", name, error).submit();
                UtilMessage.message(sender, "core.prefix.command", "core.command.find.failed");
                return;
            }

            online.stream()
                    .filter(entry -> entry.getWhereabouts().getName().equalsIgnoreCase(name))
                    .findFirst()
                    .ifPresentOrElse(found -> reply(sender, found),
                            () -> UtilMessage.message(sender, "core.prefix.command", "core.command.find.offline",
                                    Component.text(name, NamedTextColor.YELLOW)));
        });
    }

    private void reply(CommandSender sender, LocatedPlayer found) {
        final Component name = Component.text(found.getWhereabouts().getName(), NamedTextColor.YELLOW);
        final Component proxy = Component.text(found.getWhereabouts().getProxy(), NamedTextColor.YELLOW);
        if (found.getLabel() == null) {
            UtilMessage.message(sender, "core.prefix.command", "core.command.find.moving", name, proxy);
        } else {
            UtilMessage.message(sender, "core.prefix.command", "core.command.find.message", name,
                    Component.text(found.getLabel(), NamedTextColor.GREEN), proxy);
        }
    }

    @Override
    public List<String> processTabComplete(CommandSender sender, String[] args) {
        return args.length == 1 ? completions.players(args[0]) : List.of();
    }

    @Override
    public String getArgumentType(int argCount) {
        return ArgumentType.NONE.name();
    }

    @Override
    public Rank getRequiredRank() {
        return Rank.HELPER;
    }
}
