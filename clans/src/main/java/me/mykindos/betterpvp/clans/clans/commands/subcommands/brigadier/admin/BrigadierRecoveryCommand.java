package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;


@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierRecoveryCommand extends ClanBrigadierCommand {

    private final CommandArgument<Clan> clan = CommandArgument.of("Clan", BPvPClansArgumentTypes::clan);

    @Inject
    protected BrigadierRecoveryCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "triggerrecovery", "clans.command.clan-recovery.description");
        getAliases().add("clanrecovery");
        anySender(this::run, clan);
    }

    private void run(CommandInput input) {
        final Clan target = input.get(clan);
        clientManager.sendMessageToRank("clans.prefix", Translations.component("clans.command.clan.recovery.notification",
                Component.text(input.sender().getName(), NamedTextColor.YELLOW),
                Component.text(target.getName(), NamedTextColor.YELLOW)), Rank.HELPER);

        clanManager.startInsuranceRollback(target);
    }
}
