package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanInviteMemberEvent;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierInviteSubCommand extends BrigadierClanSubCommand {

    private final CommandArgument<Player> invitablePlayer = CommandArgument.of("Invitable Player", BPvPClansArgumentTypes::invitablePlayer)
            .requires(this::executorHasAClan);

    @Inject
    protected BrigadierInviteSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "invite", "clans.command.invite.description");
        clanOnly(this::run, invitablePlayer);
    }

    private void run(ClanInput input) throws CommandSyntaxException {
        final Player target = input.get(invitablePlayer);

        final Player player = input.player();

        final Clan origin = input.clan();

        final Client executorClient = clientManager.search().online(player);
        final Client targetClient = clientManager.search().online(target);

        clanManager.canInviteToClan(executorClient, targetClient);

        doInvite(player, origin, target);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }

    /**
     *
     * @param inviter the player inviting
     * @param clan the clan that this invitation is happening in
     * @param toInvite the member to invite
     */
    private void doInvite(Player inviter, Clan clan, Player toInvite) {
        UtilServer.callEvent(new ClanInviteMemberEvent(inviter, clan, toInvite));
    }
}
