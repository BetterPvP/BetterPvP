package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.delayedactions.events.ClanCoreTeleportEvent;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierCoreSubCommand extends BrigadierClanSubCommand {

    private final CommandArgument<Clan> clan = CommandArgument.of("Clan", BPvPClansArgumentTypes::clan)
            .requires(this::senderIsAdministrating);

    @Inject
    protected BrigadierCoreSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "core", "clans.command.core.description");
        this.getAliases().add("home");
        clanOnly(this::teleportToOwnCore);
        playerOnly(this::teleportToCore, clan);
    }

    private void teleportToOwnCore(ClanInput input) throws CommandSyntaxException {
        final Player executor = input.player();
        final Client client = input.client();
        final Clan executorClan = input.clan();

        ClanCore core = executorClan.getCore();
        if (!core.isSet()) {
            throw ClanArgumentException.NO_CORE_SET.create(executorClan);
        }

        UtilServer.callEvent(new ClanCoreTeleportEvent(executor, () -> core.teleport(executor, client, true)));
    }

    private void teleportToCore(PlayerInput input) throws CommandSyntaxException {
        final Player executor = input.player();
        final Client client = input.client();
        final Clan targetClan = input.get(clan);
        ClanCore core = targetClan.getCore();
        if (!core.isSet()) {
            throw ClanArgumentException.NO_CORE_SET.create(targetClan);
        }
        core.teleport(executor, client, false);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.RECRUIT;
    }
}
