package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDItem;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.menu.CachedLogMenu;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Set;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDController;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;

@Singleton
@CustomLog
public class BrigadierSearchCommand extends BrigadierCommand {

    private final CommandArgument<UUIDItem> itemId = CommandArgument.of("Item Id", BPvPArgumentTypes::uuidItem);
    private final CommandArgument<String> playerName = CommandArgument.of("Player Name", BPvPArgumentTypes::playerName);

    private final LogRepository logRepository;
    private final UUIDController uuidController;

    @Inject
    public BrigadierSearchCommand(ClientManager clientManager, LogRepository logRepository, UUIDController uuidController) {
        super(clientManager, "search", "core.command.search.description");
        this.logRepository = logRepository;
        this.uuidController = uuidController;
        playerOnly(input -> searchOnline(input.player()), literal("online"));
        playerOnly(this::searchItem, itemId);
        playerOnly(this::searchPlayer, playerName);
    }

    private void searchItem(PlayerInput input) {
        final UUIDItem item = input.get(itemId);
        final Player executor = input.player();
        new CachedLogMenu(
                item.getIdentifier(),
                LogContext.ITEM,
                item.getUuid().toString(),
                "ITEM_",
                CachedLogMenu.ITEM,
                JavaPlugin.getPlugin(Core.class),
                logRepository,
                null)
                    .show(executor);
    }

    private void searchPlayer(PlayerInput input) {
        final String targetName = input.get(playerName);
        final Player executor = input.player();
        getOfflineClientByName(targetName, executor).thenAccept(clientOptional -> {
            if (clientOptional.isEmpty()) return;
            final Client targetClient = clientOptional.get();
            CachedLogMenu cachedLogMenu = new CachedLogMenu(
                    targetClient.getName(),
                    LogContext.CLIENT,
                    targetClient.getUniqueId().toString(),
                    "ITEM_",
                    CachedLogMenu.ITEM,
                    JavaPlugin.getPlugin(Core.class),
                    logRepository,
                    null);
            UtilServer.runTask(JavaPlugin.getPlugin(Core.class), () -> {
                cachedLogMenu.show(executor);
            });
        });
    }

    /**
     * Lists the tracked items every online player holds, and tells staff who looked.
     */
    private void searchOnline(Player executor) {
        clientManager.sendMessageToRank("core.prefix.search", Translations.component("core.command.search.online.retrieving",
                Component.text(executor.getName())), Rank.TRIAL_MOD);

        boolean anyFound = false;
        for (Player online : Bukkit.getOnlinePlayers()) {
            final Set<UUIDItem> items = uuidController.getUUIDItems(online).keySet();
            if (items.isEmpty()) {
                continue;
            }
            anyFound = true;
            Component component = Translations.component("core.command.search.online.holding", Component.text(online.getName()));
            for (UUIDItem uuidItem : items) {
                component = component.appendNewline().append(Translations.component("core.command.search.online.entry",
                        Component.text(uuidItem.getIdentifier()), Component.text(uuidItem.getUuid().toString())));
            }
            UtilMessage.message(executor, "core.prefix.search", component);
        }
        if (!anyFound) {
            UtilMessage.message(executor, "core.prefix.search", "core.command.search.online.none");
        }
    }
}
