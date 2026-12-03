package me.mykindos.betterpvp.shops.shops.items;

import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.ShopsComponent;
import me.mykindos.betterpvp.shops.ShopsHarness;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Two servers of one realm share each dynamic item's stock row, so neither undoes what the other sold. */
class SharedStockTest {

    private PluginHarness<Shops, ShopsComponent> harness;
    private ShopItemRepository repository;

    @BeforeEach
    void setUp() {
        harness = ShopsHarness.boot();
        repository = harness.getComponent().shopManager().getShopItemRepository();
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void aServerThatSoldNothingDoesNotUndoWhatAnotherSold() {
        // Each server loads its own copy of the stock
        final DynamicShopItem onCamp = firstDynamic(repository.getAllShopItems().join());
        final DynamicShopItem onSpawn = sameItem(repository.getAllShopItems().join(), onCamp);
        final int before = onCamp.getCurrentStock();

        onCamp.setCurrentStock(before + 50);
        repository.updateStock(List.of(onCamp));
        repository.updateStock(List.of(onSpawn));

        assertEquals(before + 50, sameItem(repository.getAllShopItems().join(), onCamp).getCurrentStock());
    }

    @Test
    void theHourlyDriftMovesSharedStockOnceForTheWholeRealm() {
        final DynamicShopItem item = firstDynamic(repository.getAllShopItems().join());
        item.setCurrentStock(0);
        repository.updateStock(List.of(item));
        final long hour = TimeUnit.HOURS.toMillis(1);
        final long now = System.currentTimeMillis();

        // Two servers run their hourly drift a few seconds apart
        repository.driftStock(now, hour - 1).join();
        repository.driftStock(now + 5_000, hour - 1).join();

        final int step = item.getBaseStock() / 15;
        assertEquals(step, sameItem(repository.getAllShopItems().join(), item).getCurrentStock());

        repository.driftStock(now + hour, hour - 1).join();
        assertEquals(2 * step, sameItem(repository.getAllShopItems().join(), item).getCurrentStock());
    }

    private static DynamicShopItem firstDynamic(Map<String, List<IShopItem>> items) {
        return items.values().stream().flatMap(List::stream)
                .filter(DynamicShopItem.class::isInstance).map(DynamicShopItem.class::cast)
                .filter(item -> item.getCurrentStock() + 50 <= item.getMaxStock())
                .findFirst().orElseThrow(() -> new AssertionError("the shops have no dynamic item to test with"));
    }

    private static DynamicShopItem sameItem(Map<String, List<IShopItem>> items, DynamicShopItem like) {
        return items.values().stream().flatMap(List::stream)
                .filter(DynamicShopItem.class::isInstance).map(DynamicShopItem.class::cast)
                .filter(item -> item.getId() == like.getId())
                .findFirst().orElseThrow();
    }
}
