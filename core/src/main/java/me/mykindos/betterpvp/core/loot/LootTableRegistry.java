package me.mykindos.betterpvp.core.loot;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.loot.loader.ContentLootTableLoader;
import me.mykindos.betterpvp.core.loot.loader.LootTableLoader;
import me.mykindos.betterpvp.core.loot.session.LootSession;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import net.kyori.adventure.audience.Audience;
import org.bukkit.Bukkit;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static me.mykindos.betterpvp.core.loot.session.LootSessionController.GLOBAL_SCOPE;

/**
 * Registry for managing loot tables.
 */
@PluginAdapter("Core")
@Singleton
@CustomLog
public class LootTableRegistry implements Reloadable {

    /**
     * The map of registered loot tables.
     */
    private final Map<String, LootTable> lootTables = new HashMap<>();
    private final LootTableLoader loader;

    @Inject
    LootTableRegistry(ContentLootTableLoader contentLoader) {
        this.loader = contentLoader;
    }

    /**
     * Gets the map of registered loot tables.
     * @return The map of registered loot tables.
     */
    public Map<String, LootTable> getLoaded() {
        return Collections.unmodifiableMap(this.lootTables);
    }

    /**
     * Gets a loot table by its ID.
     * @param id The ID of the loot table to retrieve.
     * @return The loot table with the given ID, or an empty loot table if not found.
     */
    public LootTable loadLootTable(String id) {
        if (!this.lootTables.containsKey(id)) {
            log.error("Tried to load loot table {} but it was not found in the loaded tables, using an empty loot table instead!", id).submit();
            return LootTable.builder().id(id).build();
        }
        return this.lootTables.get(id);
    }

    /**
     * Reloads the configuration or state of this class.
     */
    @Override
    public void reload() {
        this.lootTables.clear();
        for (LootTable lootTable : loader.load()) {
            this.lootTables.put(lootTable.getId(), lootTable);
        }

        final Collection<LootTable> tables = this.lootTables.values();
        GLOBAL_SCOPE.clear();
        tables.forEach(table -> GLOBAL_SCOPE.put(table.getId(), LootSession.newSession(table, Audience.audience(Bukkit.getOnlinePlayers()))));
    }
}
