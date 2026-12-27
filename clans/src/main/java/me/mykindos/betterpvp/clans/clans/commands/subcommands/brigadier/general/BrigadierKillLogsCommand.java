package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.clans.logging.menu.ClanKillLogMenu;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import org.bukkit.entity.Player;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierKillLogsCommand extends ClanBrigadierCommand {

    private final CommandArgument<Clan> clan = CommandArgument.of("Clan", BPvPClansArgumentTypes::clan)
            .requires(this::senderIsAdministrating);

    @Inject
    protected BrigadierKillLogsCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "killlogs", "clans.command.kill-logs.description");
        clanOnly(this::showOwn);
        playerOnly(this::showClan, clan);
    }

    private void showOwn(ClanInput input) {
        final Player executor = input.player();
        final Clan executorClan = input.clan();

        new ClanKillLogMenu(executorClan, clanManager).show(executor);
    }

    private void showClan(PlayerInput input) {
        final Clan target = input.get(clan);
        final Player executor = input.player();
        new ClanKillLogMenu(target, clanManager).show(executor);
    }

    @Override
    public boolean requirement(CommandSourceStack source) {
        return super.requirement(source) && (executorHasAClan(source) || senderIsAdministrating(source));
    }
}
