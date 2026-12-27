package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general.bank;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierBankSubCommand extends BrigadierClanSubCommand {

    @Inject
    protected BrigadierBankSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "bank", "clans.command.bank.description");
        clanOnly(this::run);
    }

    private void run(ClanInput input) {
        final Player executor = input.player();
        final Clan executorClan = input.clan();
        UtilMessage.message(executor, "clans.prefix", "clans.command.clan.bank.balance",
                Component.text("$" + UtilFormat.formatNumber(executorClan.getBalance()), NamedTextColor.GREEN));
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.RECRUIT;
    }
}
