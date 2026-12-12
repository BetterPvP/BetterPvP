package me.mykindos.betterpvp.core.loot.serialization;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.loot.AwardStrategy;
import me.mykindos.betterpvp.core.loot.Loot;
import me.mykindos.betterpvp.core.loot.LootContext;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.PityRule;
import me.mykindos.betterpvp.core.loot.WeightDistributionStrategy;
import me.mykindos.betterpvp.core.loot.WeightedEntry;
import me.mykindos.betterpvp.core.loot.chest.BigLootChest;
import me.mykindos.betterpvp.core.loot.chest.LootChest;
import me.mykindos.betterpvp.core.loot.chest.LootChestManager;
import me.mykindos.betterpvp.core.loot.economy.DroppedCoinLoot;
import me.mykindos.betterpvp.core.loot.entity.EntitySpawnLoot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DisplayName("A loot table file's weights, rolls, award strategy, conditions and pity rules are read as written")
class LootTableShapeTest {

    private final Gson gson = new GsonBuilder()
            .registerTypeAdapter(LootTable.class, new LootTableDeserializer(mock(ItemFactory.class),
                    mock(ClientManager.class), mock(Ledger.class), () -> mock(LootChestManager.class)))
            .create();
    private final Loot<?, ?> custom = mock(Loot.class);

    @BeforeEach
    void registerEntry() {
        LootEntryRegistry.register("test_shape", (obj, strategy) -> mock(Loot.class));
    }

    @AfterEach
    void unregisterEntry() {
        LootEntryRegistry.unregister("test_shape");
    }

    @Test
    @DisplayName("each entry's weight is read as missing, a number, a constant or an expression")
    void weightsAreRead() {
        final LootTable table = table("""
                "entries": [
                  {"id": "none", "type": "test_shape"},
                  {"id": "plain", "type": "test_shape", "weight": 7},
                  {"id": "constant", "type": "test_shape", "weight": {"type": "CONSTANT", "value": 3}},
                  {"id": "expression", "type": "test_shape",
                   "weight": {"type": "EXPRESSION", "expression": "2 + 2", "fallback": 1, "preview": 5}},
                  {"id": "fallback", "type": "test_shape", "weight": {"type": "EXPRESSION", "expression": "2", "fallback": 4}}
                ]""");

        final List<Integer> weights = table.getWeightedEntries().stream().map(WeightedEntry::getDefaultWeight).toList();
        assertEquals(List.of(0, 7, 3, 5, 4), weights);
    }

    @Test
    @DisplayName("an unknown or malformed weight is refused")
    void badWeightsAreRefused() {
        assertThrows(JsonParseException.class, () -> table("""
                "entries": [{"id": "a", "type": "test_shape", "weight": {"type": "SQUARE"}}]"""));
        assertThrows(JsonParseException.class, () -> table("""
                "entries": [{"id": "a", "type": "test_shape", "weight": [1, 2]}]"""));
    }

    @Test
    @DisplayName("constant, random, progressive and expression roll counts are all read, and others refused")
    void rollStrategiesAreRead() {
        final LootContext context = mock(LootContext.class);

        assertEquals(3, parse("{\"type\": \"CONSTANT\", \"rolls\": 3}", "").getRollCountFunction().apply(context));
        for (int roll = 0; roll < 20; roll++) {
            final int count = parse("{\"type\": \"RANDOM\", \"min\": 2, \"max\": 4}", "").getRollCountFunction()
                    .apply(context);
            assertTrue(count >= 2 && count <= 4, String.valueOf(count));
        }
        assertNotNull(parse("{\"type\": \"PROGRESSIVE\", \"baseRolls\": 1, \"rollIncrement\": 1, \"maxRolls\": 5}", "")
                .getRollCountFunction());
        assertNotNull(parse("{\"type\": \"EXPRESSION\", \"expression\": \"1 + 1\"}", "").getRollCountFunction());
        assertThrows(JsonParseException.class, () -> parse("{\"type\": \"DICE\"}", ""));
    }

    @Test
    @DisplayName("big and custom loot chests are read, and unknown chests, strategies and pitches are refused")
    void awardStrategiesAreRead() {
        assertInstanceOf(BigLootChest.class, award("{\"type\": \"LOOT_CHEST\", \"chestType\": \"BIG\"}").getAwardStrategy());
        assertInstanceOf(LootChest.class, award("""
                {"type": "LOOT_CHEST", "chestType": "CUSTOM", "mythicMobName": "Chest", "dropDelay": 20,
                 "dropInterval": 5, "soundEffect": {"key": "minecraft:block.chest.open", "pitch": 1.0, "volume": 1.0}}
                """).getAwardStrategy());
        assertSame(AwardStrategy.DEFAULT,
                award("{\"type\": \"DEFAULT\"}").getAwardStrategy());

        assertThrows(JsonParseException.class, () -> award("{\"type\": \"LOOT_CHEST\", \"chestType\": \"HUGE\"}"));
        assertThrows(JsonParseException.class, () -> award("{\"type\": \"MAIL\"}"));
        assertThrows(IllegalArgumentException.class, () -> award("""
                {"type": "LOOT_CHEST", "chestType": "CUSTOM", "mythicMobName": "Chest", "dropDelay": 20,
                 "dropInterval": 5, "soundEffect": {"key": "minecraft:block.chest.open", "pitch": 3.0, "volume": 1.0}}
                """));
    }

    @Test
    @DisplayName("conditions attach to entries, pity rules find their entry by id, and unknown entry types are skipped")
    void conditionsPityAndUnknownTypes() {
        LootEntryRegistry.register("test_custom_shape", (obj, strategy) -> custom);
        try {
            final LootTable table = table("""
                    "weightDistribution": "PROGRESSIVE",
                    "entries": [
                      {"id": "rare", "type": "test_custom_shape", "weight": 1, "condition": "1 > 0"},
                      {"id": "gone", "type": "not_a_type", "weight": 1}
                    ],
                    "guaranteed": [{"type": "not_a_type"}, {"type": "test_shape", "condition": "1 > 0"}],
                    "pityRules": [
                      {"entryId": "rare", "maxAttempts": 10, "weightIncrement": 2},
                      {"entryId": "gone", "maxAttempts": 10, "weightIncrement": 2}
                    ]""");

            assertEquals(1, table.getWeightedEntries().size());
            assertEquals(1, table.getGuaranteedLoot().size());
            assertEquals(WeightDistributionStrategy.PROGRESSIVE, table.getWeightDistributionStrategy());
            final PityRule pity = table.getPityRules().getFirst();
            assertEquals(1, table.getPityRules().size());
            assertSame(custom, pity.getLoot());
            assertEquals(10, pity.getMaxAttempts());
            assertEquals(2, pity.getWeightIncrement());
        } finally {
            LootEntryRegistry.unregister("test_custom_shape");
        }
    }

    @Test
    @DisplayName("dropped coins and spawned entities are built in, with the spawn's options optional")
    void coinsAndSpawnsAreBuiltIn() {
        final List<Loot<?, ?>> loot = table("""
                "entries": [], "guaranteed": [
                  {"type": "dropped_coin", "coinType": "BAR", "minAmount": 1, "maxAmount": 2},
                  {"type": "entity_spawn", "entityType": "zombie"},
                  {"type": "entity_spawn", "entityType": "SKELETON", "launchAtSource": true, "pdcMarkerKey": "boss"}
                ]""").getGuaranteedLoot();

        assertInstanceOf(DroppedCoinLoot.class, loot.get(0));
        assertInstanceOf(EntitySpawnLoot.class, loot.get(1));
        assertInstanceOf(EntitySpawnLoot.class, loot.get(2));
    }

    @Test
    @DisplayName("an item id that isn't a key is refused")
    void malformedItemIdsAreRefused() {
        assertThrows(NullPointerException.class, () -> table("""
                "entries": [], "guaranteed": [{"type": "given_item", "itemId": "Not A Key!", "minYield": 1, "maxYield": 1}]
                """));
    }

    private LootTable table(String body) {
        final String withEntries = body.contains("\"entries\"") ? body : body + ", \"entries\": []";
        return gson.fromJson("""
                {"name": "test", "replacementStrategy": "UNSET", "rollStrategy": {"type": "CONSTANT", "rolls": 1},
                 %s}
                """.formatted(withEntries), LootTable.class);
    }

    private LootTable award(String strategy) {
        return parse("{\"type\": \"CONSTANT\", \"rolls\": 1}", "\"awardStrategy\": " + strategy + ",");
    }

    private LootTable parse(String rollStrategy, String extra) {
        return gson.fromJson("""
                {"name": "test", "replacementStrategy": "UNSET", "rollStrategy": %s, %s "entries": []}
                """.formatted(rollStrategy, extra), LootTable.class);
    }
}
