package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Optional;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.menu.CachedLogMenu;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Opens the logs of any clan by name, or of a disbanded clan by its id. Needs no clan of its own.
 */
@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierAdminLogsCommand extends ClanBrigadierCommand {

    private final CommandArgument<String> clan = CommandArgument.of("clan", StringArgumentType::string)
            .suggestsWith((context, builder) -> BPvPClansArgumentTypes.clan().listSuggestions(context, builder));

    private final LogRepository logRepository;

    @Inject
    protected BrigadierAdminLogsCommand(ClientManager clientManager, ClanManager clanManager, LogRepository logRepository) {
        super(clientManager, clanManager, "adminlogs", "clans.command.admin-logs.description");
        this.logRepository = logRepository;
        playerOnly(this::run, clan);
    }

    private void run(PlayerInput input) {
        final Player executor = input.player();
        final String typed = input.get(clan);
        final Optional<String> clanId = clanId(typed);
        if (clanId.isEmpty()) {
            UtilMessage.message(executor, "clans.prefix", "clans.command.clan.admin-logs.invalid-id",
                    Component.text(typed, NamedTextColor.YELLOW));
            return;
        }
        final String title = clanManager.getClanByName(typed).map(Clan::getName).orElse(typed);
        new CachedLogMenu(title, LogContext.CLAN, clanId.get(), null, CachedLogMenu.CLANS,
                JavaPlugin.getPlugin(Clans.class), logRepository, null).show(executor);
    }

    /**
     * @param input a clan name, or the id of a clan, disbanded ones included
     * @return the clan id the logs are kept under, or empty when the input is neither
     */
    Optional<String> clanId(String input) {
        final Optional<Clan> clan = clanManager.getClanByName(input);
        if (clan.isPresent()) {
            return Optional.of(Long.toString(clan.get().getId()));
        }
        try {
            return Optional.of(Long.toString(Long.parseLong(input)));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }
}
