package me.mykindos.betterpvp.clans.clans.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.ClanSubCommand;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.SubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@Singleton
@SubCommand(ClanCommand.class)
public class ListSubCommand extends ClanSubCommand {

    @Inject
    ListSubCommand(ClanManager clanManager, ClientManager clientManager) {
        super(clanManager, clientManager);
    }

    @Override
    public String getName() {
        return "list";
    }

    @Override
    public String getDescription() {
        return "clans.command.list.description";
    }

    @Override public String getUsage() {
        return super.getUsage() + " [pageNumber]";
    }


    @Override
    public void execute(Player player, Client client, String... args) {;
        int numPerPage = 10;
        int pageNumber = 1;

        if (args.length >= 1) {
            try {
                pageNumber = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                //pass
            }
        }

        List<Clan> clansList = new ArrayList<>(clanManager.getObjects().values());
        Collections.sort(clansList, Comparator.comparing(Clan::getOnlineMemberCount));
        Collections.reverse(clansList);

        Component component = Translations.component("clans.command.clan.list.header");

        int count = 0;
        int start = (pageNumber - 1) * numPerPage;
        int end = start + numPerPage;
        int size = clansList.size();
        int totalPages = size /numPerPage;
        if (size % numPerPage > 0) {
            totalPages++;
        }

        Clan playerClan = clanManager.getClanByPlayer(player).orElse(null);


        component = component.append(Translations.component("clans.command.clan.pagination",
                Component.text(pageNumber, NamedTextColor.WHITE),
                Component.text(totalPages, NamedTextColor.WHITE)).color(NamedTextColor.GRAY));

        if (start <= size) {
            if (end > size) end = size;
            for (Clan clan : clansList.subList(start, end)) {
                if (count == numPerPage) break;
                component = component.append(addClanComponent(playerClan, clan));
                count++;
            }
        }
        UtilMessage.message(player, CLANS_PREFIX, component);
    }



    private Component addClanComponent(Clan playerClan, Clan clan) {
        Component component = Component.empty().appendNewline();

        List<ClanMember> clanMembers = clan.getMembers();
        ClanRelation clanRelation = clanManager.getRelation(playerClan, clan);

        //possible logic error, unable to test with multiple people in a Clan and one offline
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

    @Override
    public boolean canExecuteWithoutClan() {
        return true;
    }
}
