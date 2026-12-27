package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanRequestNeutralEvent;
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
public class BrigadierNeutralCommand extends BrigadierClanSubCommand {

    private final CommandArgument<Clan> neutralableClan = CommandArgument
            .of("Neutralable Clan", () -> ClanArgument.ofRelation("Neutralable Clan", clanManager, clanManager::canNeutralThrow))
            .requires(this::executorHasAClan);

    @Inject
    protected BrigadierNeutralCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "neutral", "clans.command.neutral.description");
        clanOnly(this::run, neutralableClan);
    }

    private void run(ClanInput input) throws CommandSyntaxException {
        Clan target = input.get(neutralableClan);
        final Player player = input.player();

        Clan origin = input.clan();

        doNeutral(player, origin, target);
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }

    private void doNeutral(Player originPlayer, Clan origin, Clan target) throws CommandSyntaxException {
        UtilServer.callEvent(new ClanRequestNeutralEvent(originPlayer, origin, target));
    }
}
