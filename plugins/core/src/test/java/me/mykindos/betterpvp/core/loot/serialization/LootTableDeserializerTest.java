package me.mykindos.betterpvp.core.loot.serialization;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.loot.Loot;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.chest.LootChestManager;
import me.mykindos.betterpvp.core.loot.chest.SmallLootChest;
import me.mykindos.betterpvp.core.loot.economy.GivenCoinLoot;
import me.mykindos.betterpvp.core.loot.item.DroppedItemLoot;
import me.mykindos.betterpvp.core.loot.item.GivenItemLoot;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LootTableDeserializerTest {

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final Gson gson = new GsonBuilder()
            .registerTypeAdapter(LootTable.class, new LootTableDeserializer(itemFactory, mock(ClientManager.class),
                    mock(Ledger.class), () -> mock(LootChestManager.class)))
            .create();

    @AfterEach
    void tearDown() {
        LootEntryRegistry.unregister("test_custom");
    }

    private LootTable parse(String guaranteed, String awardStrategy) {
        return gson.fromJson("""
                {"name": "test", "replacementStrategy": "UNSET", "rollStrategy": {"type": "CONSTANT", "rolls": 1},
                 %s "entries": [], "guaranteed": [%s]}
                """.formatted(awardStrategy, guaranteed), LootTable.class);
    }

    @Test
    void builtInItemLootUsesTheFactoryItWasGiven() {
        final ItemRegistry registry = mock(ItemRegistry.class);
        final BaseItem baseItem = mock(BaseItem.class);
        final ItemInstance instance = mock(ItemInstance.class);
        when(itemFactory.getItemRegistry()).thenReturn(registry);
        when(registry.getItem(NamespacedKey.fromString("betterpvp:test"))).thenReturn(baseItem);
        when(itemFactory.create(baseItem)).thenReturn(instance);

        final List<Loot<?, ?>> loot = parse("""
                {"type": "given_item", "itemId": "betterpvp:test", "minYield": 1, "maxYield": 2},
                {"type": "dropped_item", "itemId": "betterpvp:test", "minYield": 1, "maxYield": 1}
                """, "").getGuaranteedLoot();

        assertInstanceOf(GivenItemLoot.class, loot.get(0));
        assertInstanceOf(DroppedItemLoot.class, loot.get(1));
        assertSame(instance, ((GivenItemLoot) loot.get(0)).getReward());
    }

    @Test
    void builtInCoinLootParses() {
        final List<Loot<?, ?>> loot = parse("""
                {"type": "given_coin", "coinType": "BAR", "minAmount": 1, "maxAmount": 3}
                """, "").getGuaranteedLoot();

        assertInstanceOf(GivenCoinLoot.class, loot.getFirst());
    }

    @Test
    void lootChestAwardStrategyParses() {
        final LootTable table = parse("", """
                "awardStrategy": {"type": "LOOT_CHEST", "chestType": "SMALL"},
                """);

        assertInstanceOf(SmallLootChest.class, table.getAwardStrategy());
    }

    @Test
    void typesOtherModulesRegisterStillParse() {
        final Loot<?, ?> custom = mock(Loot.class);
        LootEntryRegistry.register("test_custom", (obj, strategy) -> custom);

        final List<Loot<?, ?>> loot = parse("{\"type\": \"test_custom\"}", "").getGuaranteedLoot();

        assertEquals(List.of(custom), loot);
    }
}
