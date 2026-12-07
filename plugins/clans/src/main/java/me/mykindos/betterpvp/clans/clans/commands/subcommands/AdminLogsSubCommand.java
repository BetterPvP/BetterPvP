package me.mykindos.betterpvp.clans.clans.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.ClanSubCommand;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventStore;
import me.mykindos.betterpvp.clans.logging.menu.ClanLogMenu;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.Optional;

@Singleton
public class AdminLogsSubCommand extends ClanSubCommand {

    private final Clans clans;
    private final ClanEventStore events;

    @Inject
    AdminLogsSubCommand(ClanManager clanManager, ClientManager clientManager, Clans clans, ClanEventStore events) {
        super(clanManager, clientManager);
        this.clans = clans;
        this.events = events;
    }

    @Override
    public String getName() {
        return "adminlogs";
    }

    @Override
    public String getDescription() {
        return "clans.command.admin-logs.description";
    }

    @Override
    public String getUsage() {
        return super.getUsage() + " <clanname|clanid>";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length < 1) {
            UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.admin-logs.usage", Component.text(getUsage()));
            return;
        }
        Optional<Clan> clanOptional = clanManager.getClanByName(args[0]);

        if (clanOptional.isPresent()) {
            Clan clan = clanOptional.get();
            new ClanLogMenu(clan.getName(), clan.getId(), events, clans, null).show(player);
            return;
        }
        // A disbanded clan is only found by its id
        long clanId;
        try {
            clanId = Long.parseLong(args[0]);
        } catch (NumberFormatException ignored) {
            UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.admin-logs.invalid-id", Component.text(args[0], NamedTextColor.YELLOW));
            return;
        }
        new ClanLogMenu(args[0], clanId, events, clans, null).show(player);

    }

    @Override
    public boolean canExecuteWithoutClan() {
        return true;
    }

    @Override
    public String getArgumentType(int argCount) {
        return argCount == 1 ? ClanArgumentType.CLAN.name() : ArgumentType.NONE.name();
    }
}