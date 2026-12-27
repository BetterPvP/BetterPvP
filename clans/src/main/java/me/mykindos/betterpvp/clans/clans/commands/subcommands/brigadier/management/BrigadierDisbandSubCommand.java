package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandEvent;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.menu.impl.ConfirmationMenu;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierDisbandSubCommand extends BrigadierClanSubCommand {

    @Inject
    protected BrigadierDisbandSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "disband", "clans.command.disband-clan.description");
        clanOnly(this::run);
    }

    private void run(ClanInput input) throws CommandSyntaxException {
        final Player executor = input.player();
        final Clan executorClan = input.clan();

        if (clanManager.getPillageHandler().isBeingPillaged(executorClan)){
            throw ClanArgumentException.CLAN_CANNOT_ACTION_WHILE_BEING_PILLAGING.create(executorClan);
        }

        new ConfirmationMenu(menuTitle(executor, "clans.command.clan.disband.confirmation"), success -> {
            if (success) {
                UtilServer.callEvent(new ClanDisbandEvent(executor, executorClan));
            }
        }).show(executor);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.LEADER;
    }
}
