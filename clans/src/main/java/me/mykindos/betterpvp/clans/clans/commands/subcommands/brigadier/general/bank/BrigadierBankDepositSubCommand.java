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
public class BrigadierBankDepositSubCommand extends BrigadierClanSubCommand {

    private final CommandArgument<Integer> amount = CommandArgument.of("amount", () -> IntegerArgumentType.integer(1));

    @Inject
    protected BrigadierBankDepositSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "deposit", "clans.command.bank-deposit.description");
        clanOnly(this::run, amount);
    }

    private void run(ClanInput input) {
        final Player executor = input.player();
        final Client executorClient = input.client();
        final Clan executorClan = input.clan();

        final Gamer gamer = executorClient.getGamer();

        final int amountToDeposit = input.get(amount);
        if (gamer.getBalance() < amountToDeposit) {
            UtilMessage.message(executor, "clans.prefix", "clans.command.clan.bank.deposit.insufficient-funds");
            return;
        }

        executorClan.saveProperty(ClanProperty.BALANCE, executorClan.getBalance() + amountToDeposit);
        gamer.saveProperty(GamerProperty.BALANCE, gamer.getBalance() - amountToDeposit);

        executorClan.messageClan("clans.command.clan.bank.deposit.success", new Object[]{
                Component.text(executor.getName(), NamedTextColor.YELLOW), Component.text("$" + amountToDeposit, NamedTextColor.GREEN)}, null, true);
        log.info("{} deposited ${} into clan {}", executor.getName(), amountToDeposit, executorClan.getId()).submit();
    }

    @Override
    protected ClanMember.MemberRank requiredMemberRank() {
        return ClanMember.MemberRank.RECRUIT;
    }
}
