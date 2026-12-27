package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general.bank;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.BrigadierClanSubCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@Singleton
@CustomLog
@BrigadierSubCommand(BrigadierBankSubCommand.class)
public class BrigadierBankWithdrawSubCommand extends BrigadierClanSubCommand {

    private final CommandArgument<Integer> amount = CommandArgument.of("amount", () -> IntegerArgumentType.integer(1));

    @Inject
    protected BrigadierBankWithdrawSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "withdraw", "clans.command.bank-withdraw.description");
        clanOnly(this::run, amount);
    }

    private void run(ClanInput input) {
        final Player executor = input.player();
        final Client executorClient = input.client();
        final Clan executorClan = input.clan();

        final Gamer gamer = executorClient.getGamer();

        final int amountToWithdraw = input.get(amount);
        if (executorClan.getBalance() < amountToWithdraw) {
            UtilMessage.message(executor, "clans.prefix", "clans.command.clan.bank.withdraw.insufficient-funds");
            return;
        }

        executorClan.saveProperty(ClanProperty.BALANCE, executorClan.getBalance() - amountToWithdraw);
        gamer.saveProperty(GamerProperty.BALANCE, gamer.getBalance() + amountToWithdraw);

        executorClan.messageClan("clans.command.clan.bank.withdraw.success", new Object[]{
                Component.text(executor.getName(), NamedTextColor.YELLOW), Component.text("$" + amountToWithdraw, NamedTextColor.GREEN)}, null, true);
        log.info("{} withdrew ${} from clan {}", executor.getName(), amountToWithdraw, executorClan.getId()).submit();
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.ADMIN;
    }
}
