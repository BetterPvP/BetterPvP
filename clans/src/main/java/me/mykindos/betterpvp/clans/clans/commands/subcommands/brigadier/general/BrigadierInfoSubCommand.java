package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.Command;
import java.util.Optional;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.commands.BrigadierClansCommand;
import me.mykindos.betterpvp.clans.clans.menus.ClanMenu;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.commands.ClanBrigadierCommand;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

@Singleton
@BrigadierSubCommand(BrigadierClansCommand.class)
public class BrigadierInfoSubCommand extends ClanBrigadierCommand {

    private final CommandArgument<Clan> clanName = CommandArgument.of("Clan Name", BPvPClansArgumentTypes::clan)
            .suggestsWith((context, builder) -> {
                /*
                we need to do it this way for reasons. I have no idea why. If BPvPArgumentTypes.playerName()
                has suggestions, no suggestions will show for the client. So instead we add them to the suggestions
                here. Command still works as intended.
                */
                Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase().contains(builder.getRemainingLowerCase()))
                        .forEach(builder::suggest);
                return BPvPClansArgumentTypes.clan().listSuggestions(context, builder);
            });
    private final CommandArgument<String> clanMember = CommandArgument.of("Clan Member", BPvPArgumentTypes::playerName);

    @Inject
    protected BrigadierInfoSubCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, clanManager, "info", "clans.command.info.description");
        getAliases().add("i");
        playerOnly(this::showClan, clanName);
        playerOnly(this::showClanOfMember, clanMember);
    }

    private void showClan(PlayerInput input) {
        final Clan target = input.get(clanName);
        final Player player = input.player();
        final Clan playerClan = clanManager.getClanByPlayer(player).orElse(null);
        new ClanMenu(player, playerClan, target).show(player);
    }

    private void showClanOfMember(PlayerInput input) {
        final String targetName = input.get(clanMember);
        final CommandSender sender = input.sender();
        final Player player = input.player();
        getOfflineClientByName(targetName, sender).thenAccept(clientOptional -> {
            if (clientOptional.isEmpty()) return;
            final Client targetClient = clientOptional.get();
            final Optional<Clan> targetClanOptional = getClanByClient(targetClient, sender);
            if (targetClanOptional.isEmpty()) return;
            final Clan targetClan = targetClanOptional.get();
            final Clan playerClan = clanManager.getClanByPlayer(player).orElse(null);
            UtilServer.runTask(JavaPlugin.getPlugin(Clans.class), () -> {
                new ClanMenu(player, playerClan, targetClan).show(player);
            });
        });
    }
}
