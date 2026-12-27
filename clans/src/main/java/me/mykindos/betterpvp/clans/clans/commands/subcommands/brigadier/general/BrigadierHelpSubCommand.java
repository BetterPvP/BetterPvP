package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierHelpSubCommand extends ClanBrigadierCommand {

    private final CommandArgument<Integer> page = CommandArgument.of("page", () -> IntegerArgumentType.integer(1));
    private final CommandArgument<String> filter = CommandArgument.of("filter", StringArgumentType::word);

    private static final int NUMPERPAGE = 5;

    @Inject
    protected BrigadierHelpSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "help", "clans.command.clan-help.description");
        this.getAliases().addAll(List.of("?", "h"));
        anySender(input -> doHelp(input.context(), "", 1));
        anySender(this::showPage, page);
        anySender(this::showFiltered, filter);
        anySender(this::showFilteredPage, filter, page);
    }

    private void showPage(CommandInput input) throws CommandSyntaxException {
        int page = input.get(this.page);
        doHelp(input.context(), "", page);
    }

    private void showFiltered(CommandInput input) throws CommandSyntaxException {
        String filter = input.get(this.filter);
        doHelp(input.context(), filter, 1);
    }

    private void showFilteredPage(CommandInput input) throws CommandSyntaxException {
        String filter = input.get(this.filter);
        int page = input.get(this.page);
        doHelp(input.context(), filter, page);
    }

    private void doHelp(CommandContext<CommandSourceStack> context, String filter, int page) throws CommandSyntaxException {
        final Player player = getPlayerFromExecutor(context);

        final BrigadierCommand parent = getParent();
        List<BrigadierCommand> childCommands = Objects.requireNonNull(parent).getChildren().stream()
                .filter(child -> child.getName().toLowerCase().contains(filter.toLowerCase()))
                .filter(child -> senderHasRank(context.getSource(), child.getRequiredRank()))
                .sorted(Comparator.comparing(BrigadierCommand::getName))
                .toList();

        final int totalPages = pageCount(childCommands.size(), NUMPERPAGE);
        Component component = Translations.component("clans.command.clan.help.header").color(NamedTextColor.YELLOW)
                .append(Component.text(page + " / " + totalPages, NamedTextColor.WHITE));
        for (BrigadierCommand subCommand : page(childCommands, page, NUMPERPAGE)) {
            component = component.append(addHelpCommandComponent(context, subCommand));
        }
        UtilMessage.message(player, "clans.prefix", component);

    }

    private Component addHelpCommandComponent(CommandContext<CommandSourceStack> context, BrigadierCommand command) throws CommandSyntaxException {
        NamedTextColor color = command.requirement(context.getSource()) ? NamedTextColor.GREEN : NamedTextColor.RED;
        Component commandComponent = Component.empty();
        commandComponent = commandComponent.appendNewline()
                .append(Component.text(command.getName(), color)
                        .hoverEvent(HoverEvent.showText(command.getRequirementComponent(context)))
                        .clickEvent(ClickEvent.suggestCommand("/c " + command.getName()))
                ).appendSpace()
                .append(command.getDescriptionComponent().color(NamedTextColor.WHITE)).appendNewline()
                .append(Translations.component("clans.command.clan.help.usage-prefix").color(NamedTextColor.GOLD));

                if (command.requirement(context.getSource())) {
                    commandComponent = commandComponent.append(Component.text(command.getUsages(context.getSource(), "c"), NamedTextColor.WHITE));
                } else {
                    commandComponent = commandComponent.append(Component.text(command.getUsages(context.getSource(), "c"), NamedTextColor.WHITE)
                            .hoverEvent(HoverEvent.showText(Translations.component("clans.command.clan.help.usage-incomplete").color(NamedTextColor.WHITE)))
                    );
                }

        return commandComponent;
    }
}
