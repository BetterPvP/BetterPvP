package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierListCommand extends ClanBrigadierCommand {

    private final CommandArgument<Integer> pageNumber = CommandArgument.of("Page Number", () -> IntegerArgumentType.integer(1));

    @Inject
    protected BrigadierListCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "list", "clans.command.list.description");
        playerOnly(this::showFirstPage);
        playerOnly(this::showPage, pageNumber);
    }

    private void showFirstPage(PlayerInput input) throws CommandSyntaxException {
        Player executor = input.player();
        Clan executorClan = clanManager.getClanByPlayer(executor).orElse(null);
        doList(executor, executorClan, 1);
    }

    private void showPage(PlayerInput input) throws CommandSyntaxException {
        Player executor = input.player();
        Clan executorClan = clanManager.getClanByPlayer(executor).orElse(null);
        int page = input.get(pageNumber);
        doList(executor, executorClan, page);
    }

    private void doList(Player player, @Nullable Clan playerClan, int pageNumber) throws CommandSyntaxException {
        int numPerPage = 10;

        List<Clan> clansList = new ArrayList<>(clanManager.getObjects().values());
        Collections.sort(clansList, Comparator.comparing(Clan::getOnlineMemberCount));
        Collections.reverse(clansList);

        Component component = Translations.component("clans.command.clan.list.header").color(NamedTextColor.YELLOW);

        component = component.append(Component.text(pageNumber + " / " + pageCount(clansList.size(), numPerPage), NamedTextColor.WHITE));
        for (Clan clan : page(clansList, pageNumber, numPerPage)) {
            component = component.append(addClanComponent(playerClan, clan));
        }
        UtilMessage.message(player, "clans.prefix", component);
    }

    private Component addClanComponent(@Nullable Clan playerClan, Clan clan) throws CommandSyntaxException {
        Component component = Component.empty().appendNewline();

        List<ClanMember> clanMembers = clan.getMembers();
        ClanRelation clanRelation = clanManager.getRelation(playerClan, clan);

        int onlineMembers = clan.getOnlineMemberCount();

        NamedTextColor color = clanRelation.getPrimary();

        component = component.append(Component.text(clan.getName(), color))
                .append(Component.text(" (", NamedTextColor.YELLOW))
                .append(Component.text(onlineMembers, NamedTextColor.WHITE))
                .append(Component.text("|", NamedTextColor.YELLOW))
                .append(Component.text(clanMembers.size(), NamedTextColor.WHITE))
                .append(Component.text(")", NamedTextColor.YELLOW));

        return component;
    }
}
