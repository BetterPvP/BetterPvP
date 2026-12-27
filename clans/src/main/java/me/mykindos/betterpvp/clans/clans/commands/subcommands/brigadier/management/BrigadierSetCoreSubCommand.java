package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanSetCoreLocationEvent;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierSetCoreSubCommand extends BrigadierClanSubCommand {

    @Inject
    protected BrigadierSetCoreSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "setcore", "clans.command.set-core.description");
        this.getAliases().add("sethome");
        clanOnly(this::run);
    }

    private void run(ClanInput input) {
        final Player executor = input.player();
        final Clan executorClan = input.clan();

        UtilServer.callEvent(new ClanSetCoreLocationEvent(executor, executorClan, false));
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }
}
