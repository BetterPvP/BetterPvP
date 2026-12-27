package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanRequestTrustEvent;
import me.mykindos.betterpvp.clans.commands.arguments.types.clan.ClanArgument;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierTrustCommand extends BrigadierClanSubCommand {

    private final CommandArgument<Clan> trustableClan = CommandArgument
            .of("Trustable Clan", () -> ClanArgument.ofRelation("Trustable Clan", clanManager, clanManager::canTrustThrow))
            .requires(this::executorHasAClan);

    @Inject
    protected BrigadierTrustCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "trust", "clans.command.trust.description");
        clanOnly(this::run, trustableClan);
    }

    private void run(ClanInput input) throws CommandSyntaxException {
        final Clan target = input.get(trustableClan);
        final Player player = input.player();

        final Clan origin = input.clan();

        doTrust(player, origin, target);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }

    private void doTrust(Player originPlayer, Clan origin, Clan target) throws CommandSyntaxException {
        clanManager.canTrustThrow(origin, target);
        UtilServer.callEvent(new ClanRequestTrustEvent(originPlayer, origin, target));
    }
}
