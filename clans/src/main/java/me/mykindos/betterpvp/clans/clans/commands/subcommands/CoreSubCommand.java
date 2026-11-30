package me.mykindos.betterpvp.clans.clans.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.ClanSubCommand;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.SubCommand;
import me.mykindos.betterpvp.core.framework.delayedactions.events.ClanCoreTeleportEvent;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

@Singleton
@SubCommand(ClanCommand.class)
public class CoreSubCommand extends ClanSubCommand {

    @Inject
    CoreSubCommand(ClanManager clanManager, ClientManager clientManager) {
        super(clanManager, clientManager);
        this.aliases.add("home");
    }

    @Override
    public String getName() {
        return "core";
    }

    @Override
    public String getDescription() {
        return "clans.command.core.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        clanManager.getClanByPlayer(player).ifPresent(playerClan -> {
            ClanCore core = playerClan.getCore();
            if (!core.isSet()) {
                UtilMessage.message(player, CLANS_PREFIX, "clans.command.clan.core.not-set");
                return;
            }

            UtilServer.callEvent(new ClanCoreTeleportEvent(player, () -> {
                core.teleport(player, client, true);
            }));
        });
    }
}
