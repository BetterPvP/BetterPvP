package me.mykindos.betterpvp.core.loot.loader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.content.ContentRecord;
import me.mykindos.betterpvp.core.content.ContentRepository;
import me.mykindos.betterpvp.core.content.ContentType;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.chest.LootChestManager;
import me.mykindos.betterpvp.core.loot.serialization.LootTableDeserializer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Loads loot tables from the shared {@code content} table (the single source of
 * truth authored in the admin console), parsed by {@link LootTableDeserializer}.
 */
@Singleton
@CustomLog
public class ContentLootTableLoader implements LootTableLoader {

    private final ContentRepository contentRepository;
    private final Gson gson;

    @Inject
    ContentLootTableLoader(ContentRepository contentRepository, ItemFactory itemFactory, ClientManager clientManager,
                           Ledger ledger, Provider<LootChestManager> lootChests) {
        this.contentRepository = contentRepository;
        this.gson = new GsonBuilder()
                .registerTypeAdapter(LootTable.class, new LootTableDeserializer(itemFactory, clientManager, ledger, lootChests))
                .create();
    }

    @Override
    public Collection<LootTable> load() {
        List<LootTable> tables = new ArrayList<>();
        for (ContentRecord record : contentRepository.findPublished(ContentType.LOOT_TABLE)) {
            if (record.getPublishedJson() == null) {
                continue;
            }
            try {
                tables.add(gson.fromJson(record.getPublishedJson(), LootTable.class));
            } catch (Exception ex) {
                log.error("Failed to deserialize loot table {}", record.getId(), ex).submit();
            }
        }
        log.info("Loaded {} loot tables from content table", tables.size()).submit();
        return tables;
    }
}
