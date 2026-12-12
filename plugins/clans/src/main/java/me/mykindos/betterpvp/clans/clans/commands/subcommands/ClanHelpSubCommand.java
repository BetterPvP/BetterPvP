package me.mykindos.betterpvp.clans.clans.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.ClanSubCommand;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Singleton
public class ClanHelpSubCommand extends ClanSubCommand {

    private final Provider<ClanCommand> clanCommand;
    @Inject
    ClanHelpSubCommand(ClanManager clanManager, ClientManager clientManager,
                       Provider<ClanCommand> clanCommand) {
        super(clanManager, clientManager);
        aliases.addAll(List.of("?", "h"));

        this.clanCommand = clanCommand;
    }

    @Override
    public String getName() {
        return "help";
    }

    @Override
    public String getDescription() {
        return "clans.command.clan-help.description";
    }

    @Override public String getUsage() {
        return super.getUsage() + " [pageNumber|commandName]";
    }


    @Override
    public void execute(Player player, Client client, String... args) {;
        int numPerPage = 10;
        int pageNumber = 1;
        String commandName = "";

        if (args.length == 1) {
            try {
                pageNumber = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                commandName = args[0];
            }
        }

        List<ICommand> clanSubCommands = clanCommand.get().getSubCommands();
        clanSubCommands.sort(Comparator.comparing(ICommand::getName));

        Component component = Translations.component("clans.command.clan.help.header");

        if (!commandName.isEmpty()){
            Optional<ICommand> subCommandOptional = clanCommand.get().getSubCommand(commandName);
            if(subCommandOptional.isPresent()) {
                ICommand subCommand = subCommandOptional.get();
                if(subCommand instanceof ClanSubCommand clanSubCommand) {
                    component = component.append(Component.text(commandName, NamedTextColor.YELLOW))
                            .append(addHelpCommandComponent(clanSubCommand, client).appendNewline()
                            .append(Translations.component("clans.command.clan.help.usage-prefix"))
                            .append(Component.text("/clan ", NamedTextColor.GRAY)).append(Component.text(clanSubCommand.getUsage(), NamedTextColor.GRAY)));
                }
            }
            else {
                component = Translations.component("clans.command.clan.help.not-found", Component.text(commandName, NamedTextColor.YELLOW));
            }
        }
        else {
            int count = 0;
            int start = (pageNumber - 1) * numPerPage;
            int end = start + numPerPage;
            int size = clanSubCommands.size();
            int totalPages = size /numPerPage;
            if (size % numPerPage > 0) {
                totalPages++;
            }

            component = component.append(Translations.component("clans.command.clan.pagination",
                    Component.text(pageNumber, NamedTextColor.WHITE),
                    Component.text(totalPages, NamedTextColor.WHITE)).color(NamedTextColor.GRAY));

            if (start <= size) {
                if (end > size) end = size;
                for (ICommand subCommand : clanSubCommands.subList(start, end)) {
                    if (count == numPerPage) break;
                    if (subCommand instanceof ClanSubCommand clanSubCommand) {
                        component = component.append(addHelpCommandComponent(clanSubCommand, client));
                    }
                    count++;
                }
            }
        }
        UtilMessage.message(player, CLANS_PREFIX, component);

    }

    private Component addHelpCommandComponent(ClanSubCommand command, Client client) {
        Component component = Component.empty();
        NamedTextColor color = (command.requiresServerAdmin() ? NamedTextColor.RED : NamedTextColor.YELLOW);
        if (!command.requiresServerAdmin() || client.hasRank(Rank.ADMIN)) {
            component = component.appendNewline();
            component = component.append(Component.text("/c " + command.getName(), color).append(Component.text(": ", color))
                    .append(command.getDescriptionComponent().color(NamedTextColor.GRAY)));
        }
        return component;
    }

    @Override
    public String getArgumentType(int arg) {
        if (arg == 1) {
            return ArgumentType.SUBCOMMAND.name();
        }

        return ArgumentType.NONE.name();
    }

    @Override
    public boolean canExecuteWithoutClan() {
        return true;
    }
}
