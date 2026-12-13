package me.mykindos.betterpvp.clans.clans.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.ClanNameConfig;
import me.mykindos.betterpvp.clans.clans.commands.ClanSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ClanCreateEvent;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Optional;

import static me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator.ID_GENERATOR;

@Singleton
public class CreateClanSubCommand extends ClanSubCommand {

    private final TypedConfig<ClanNameConfig> clanNameConfig;

    private final Clans clans;
    private final IFilterService filterService;

    @Inject
    CreateClanSubCommand(ClanManager clanManager, ClientManager clientManager, Clans clans, IFilterService filterService,
                         TypedConfig<ClanNameConfig> clanNameConfig) {
        super(clanManager, clientManager);
        this.clans = clans;
        this.filterService = filterService;
        this.clanNameConfig = clanNameConfig;
    }

    @Override
    public String getName() {
        return "create";
    }

    @Override
    public String getDescription() {
        return "clans.command.create-clan.description";
    }

    @Override
    public String getUsage() {
        return super.getUsage() + " <name>";
    }

    @Override
    public void execute(Player player, Client client, String[] args) {
        if (args.length == 0) {
            UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.create.no-args");
            return;
        }

        if (clanManager.getClanByClient(client).isPresent()) {
            UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.create.already-in-clan");
            return;
        }

        String clanName = args[0];

        if (clanName.length() < clanNameConfig.get().getMinLength()) {
            UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.create.too-short", Component.text(clanNameConfig.get().getMinLength(), NamedTextColor.YELLOW));
            return;
        }

        if (clanName.length() > clanNameConfig.get().getMaxLength()) {
            UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.create.too-long", Component.text(clanNameConfig.get().getMaxLength(), NamedTextColor.YELLOW));
            return;
        }

        if (clanName.matches("^.*[^a-zA-Z0-9].*$")) {
            UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.create.invalid-chars");
            return;
        }

        filterService.isFiltered(clanName).thenAcceptAsync(filtered -> {
            if (filtered) {
                UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.create.filtered");
            } else {
                Optional<Clan> clanOptional = clanManager.getClanByName(clanName.toLowerCase());
                if (clanOptional.isEmpty()) {
                    Clan clan = new Clan(ID_GENERATOR.nextId());
                    clan.setName(clanName);
                    clan.setOnline(true);
                    clan.getProperties().registerListener(clan);

                    UtilServer.callEvent(new ClanCreateEvent(player, clan));
                } else {
                    UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.create.already-exists");
                }
            }
        }, Bukkit.getScheduler().getMainThreadExecutor(clans));


    }

    @Override
    public boolean canExecuteWithoutClan() {
        return true;
    }

}
