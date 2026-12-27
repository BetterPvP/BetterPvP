package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.clans.commands.commands.ClanInput;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.menu.CachedLogMenu;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierLogsCommand extends ClanBrigadierCommand {

    private final CommandArgument<Clan> clan = CommandArgument.of("Clan", BPvPClansArgumentTypes::clan)
            .requires(this::senderIsAdministrating);

    private final LogRepository logRepository;

    @Inject
    protected BrigadierLogsCommand(ClientManager clientManager, ClanManager clanManager, LogRepository logRepository) {
        super(clientManager, clanManager, "logs", "clans.command.logs.description");
        this.logRepository = logRepository;
        clanOnly(this::showOwn);
        playerOnly(this::showClan, clan);
    }

    private void showOwn(ClanInput input) {
        final Player executor = input.player();
        final Clan executorClan = input.clan();

        openLogs(executor, executorClan);
    }

    private void showClan(PlayerInput input) {
        final Clan target = input.get(clan);
        final Player executor = input.player();
        openLogs(executor, target);
    }

    @Override
    public boolean requirement(CommandSourceStack source) {
        return super.requirement(source) && (executorHasAClan(source) || senderIsAdministrating(source));
    }

    private void openLogs(Player executor, Clan clan) {
        new CachedLogMenu(clan.getName(), LogContext.CLAN, Long.toString(clan.getId()), null, CachedLogMenu.CLANS,
                JavaPlugin.getPlugin(Clans.class), logRepository, null).show(executor);
    }
}
