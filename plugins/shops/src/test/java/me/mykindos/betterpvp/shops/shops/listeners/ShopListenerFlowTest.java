package me.mykindos.betterpvp.shops.shops.listeners;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.components.shops.ShopCurrency;
import me.mykindos.betterpvp.core.components.shops.events.PlayerBuyItemEvent;
import me.mykindos.betterpvp.core.components.shops.events.PlayerSellItemEvent;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.inventory.inventory.ReferencingInventory;
import me.mykindos.betterpvp.core.logging.PendingLog;
import me.mykindos.betterpvp.core.logging.SubmittedLogs;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.ShopsComponent;
import me.mykindos.betterpvp.shops.ShopsHarness;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Buying and selling at a shopkeeper reach the ledger and the player's inventory through the real listener. The ledger
 * entry names the item and quantity, and the trade leaves only a console line, nothing for the database log.
 */
class ShopListenerFlowTest {

    private PluginHarness<Shops, ShopsComponent> harness;
    private PlayerMock player;
    private Gamer gamer;
    private IShopItem cobblestone;

    @BeforeEach
    void setUp() {
        harness = ShopsHarness.boot();
        player = harness.join("Mason");
        gamer = harness.client(player).getGamer();
        // Fails with the load's own cause, rather than a null from a shop that was never filled
        harness.getComponent().shopManager().whenLoaded().join();
        cobblestone = harness.getComponent().shopManager().getShopItems("Block Merchant").stream()
                .filter(item -> item.getItemKey().equals("minecraft:cobblestone"))
                .findFirst().orElseThrow();
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void buyingTakesTheCoinsAndHandsOverTheItems() {
        gamer.saveProperty(GamerProperty.BALANCE, 100);

        final PlayerBuyItemEvent event = buy(2);

        assertFalse(event.isCancelled());
        assertEquals(100 - 2 * cobblestone.getBuyPrice(), gamer.getBalance());
        assertEquals(2, count(Material.COBBLESTONE));
    }

    @Test
    void buyingWithoutEnoughCoinsChangesNothing() {
        gamer.saveProperty(GamerProperty.BALANCE, cobblestone.getBuyPrice() - 1);

        final PlayerBuyItemEvent event = buy(1);

        assertTrue(event.isCancelled());
        assertEquals("shops.purchase.insufficient-funds", event.getCancelReason());
        assertEquals(cobblestone.getBuyPrice() - 1, gamer.getBalance());
        assertEquals(0, count(Material.COBBLESTONE));
    }

    @Test
    void sellingTakesTheItemsAndPaysForThem() {
        player.getInventory().addItem(new ItemStack(Material.COBBLESTONE, 10));

        final PlayerSellItemEvent event = sell(4);

        assertFalse(event.isCancelled());
        assertEquals(4 * cobblestone.getSellPrice(), gamer.getBalance());
        assertEquals(6, count(Material.COBBLESTONE));
    }

    @Test
    void sellingMoreThanThePlayerHasIsRefused() {
        player.getInventory().addItem(new ItemStack(Material.COBBLESTONE, 3));

        final PlayerSellItemEvent event = sell(4);

        assertTrue(event.isCancelled());
        assertEquals("shops.sell.not_enough_items", event.getCancelReason());
        assertEquals(0, gamer.getBalance());
        assertEquals(3, count(Material.COBBLESTONE));
    }

    @Test
    void aPurchaseIsOnTheLedgerWithItsItemAndQuantityAndNotInTheDatabaseLog() {
        gamer.saveProperty(GamerProperty.BALANCE, 100);

        try (SubmittedLogs logs = SubmittedLogs.capture()) {
            buy(2);

            assertEquals(List.of("minecraft:cobblestone x2 for " + 2 * cobblestone.getBuyPrice()), entries("shop.buy"));
            final List<PendingLog> lines = logs.startingWith("Mason purchased 2x minecraft:cobblestone");
            assertEquals(1, lines.size());
            assertFalse(SubmittedLogs.keptInDatabase(lines.getFirst()));
        }
    }

    @Test
    void aSaleIsOnTheLedgerWithItsItemAndQuantityAndNotInTheDatabaseLog() {
        player.getInventory().addItem(new ItemStack(Material.COBBLESTONE, 10));

        try (SubmittedLogs logs = SubmittedLogs.capture()) {
            sell(4);

            assertEquals(List.of("minecraft:cobblestone x4 for " + 4 * cobblestone.getSellPrice()), entries("shop.sell"));
            final List<PendingLog> lines = logs.startingWith("Mason sold 4x minecraft:cobblestone");
            assertEquals(1, lines.size());
            assertFalse(SubmittedLogs.keptInDatabase(lines.getFirst()));
        }
    }

    /** The journalled ledger entries for {@code reason}, which the in-process ledger writes off the main thread. */
    private List<String> entries(String reason) {
        final String count = "SELECT count(*) FROM ledger_entries WHERE reason = ?";
        harness.await(() -> harness.getDatabase().getDslContext().fetchValue(count, reason) instanceof Number n
                && n.longValue() > 0);
        return harness.getDatabase().getDslContext()
                .fetch("SELECT item, quantity, amount FROM ledger_entries WHERE reason = ? ORDER BY id", reason)
                .map(row -> row.get(0) + " x" + row.get(1) + " for " + row.get(2));
    }

    private PlayerBuyItemEvent buy(int amount) {
        final PlayerBuyItemEvent event = new PlayerBuyItemEvent(player, gamer, cobblestone,
                new ItemStack(Material.COBBLESTONE), ShopCurrency.COINS);
        event.setRequestedAmount(amount);
        event.callEvent();
        return event;
    }

    private PlayerSellItemEvent sell(int amount) {
        final PlayerSellItemEvent event = new PlayerSellItemEvent(player, gamer, cobblestone,
                ReferencingInventory.fromStorageContents(player.getInventory()), ShopCurrency.COINS);
        event.setRequestedAmount(amount);
        event.callEvent();
        return event;
    }

    private int count(Material material) {
        int total = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getType() == material) {
                total += item.getAmount();
            }
        }
        return total;
    }

}
