package me.mykindos.betterpvp.core.loot.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.loot.menu.LootTableMenu;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;

/**
 * {@code /loot <table>} opens a loaded loot table's contents.
 */
@Singleton
@CustomLog
public class LootCommand extends BrigadierCommand {

    private final CommandArgument<String> table;

    private final LootTableRegistry lootTableRegistry;

    @Inject
    public LootCommand(ClientManager clientManager, LootTableRegistry lootTableRegistry) {
        super(clientManager, "loot", "core.command.loot.description");
        this.lootTableRegistry = lootTableRegistry;
        getAliases().add("droptable");
        getAliases().add("loottable");
        // Loot table ids are namespaced keys, so a single word cannot hold them
        this.table = CommandArgument.of("table", StringArgumentType::greedyString)
                .suggests(source -> lootTableRegistry.getLoaded().keySet().stream());
        playerOnly(this::run, table);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final String id = input.get(this.table);
        final LootTable table = lootTableRegistry.getLoaded().get(id);
        if (table == null) {
            UtilMessage.message(player, "core.prefix.command", "core.command.loot.not_found");
            return;
        }
        log.info("{} opened the loot table for {}", player.getName(), id).submit();
        new LootTableMenu(table, null).show(player);
    }
}
