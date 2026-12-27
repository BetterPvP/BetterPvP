package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanUntrustEvent;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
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
public class BrigadierUntrustCommand extends BrigadierClanSubCommand {

    private final CommandArgument<Clan> trustedClanArgument = CommandArgument.of("Trusted Clan", this::trustedClan)
            .requires(this::executorHasAClan);

    @Inject
    protected BrigadierUntrustCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "untrust", "clans.command.untrust.description");
        clanOnly(this::run, trustedClanArgument);
    }

    private void run(ClanInput input) {
        final Clan target = input.get(trustedClanArgument);
        final Player executor = input.player();
        final Clan executorClan = input.clan();
        UtilServer.callEvent(new ClanUntrustEvent(executor, executorClan, target));
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }

    private ClanArgument trustedClan() {
        return ClanArgument.ofRelation("Trusted Clan", clanManager, (origin, target) -> {
            if (!origin.hasTrust(target)) {
                throw ClanArgumentException.CLAN_DOES_NOT_TRUST_CLAN.create(origin, target);
            }
        });
    }
}
