package me.mykindos.betterpvp.shops.shops.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.rewards.RewardBox;
import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.components.shops.ShopCurrency;
import me.mykindos.betterpvp.core.components.shops.events.FinalPlayerBuyItemEvent;
import me.mykindos.betterpvp.core.components.shops.events.FinalPlayerSellItemEvent;
import me.mykindos.betterpvp.core.components.shops.events.PlayerBuyItemEvent;
import me.mykindos.betterpvp.core.components.shops.events.PlayerSellItemEvent;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.core.framework.economy.ledger.Movement;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.inventory.inventory.Inventory;
import me.mykindos.betterpvp.core.inventory.inventory.VirtualInventory;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilInventory;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import me.mykindos.betterpvp.shops.shops.items.DynamicShopItem;
import me.mykindos.betterpvp.shops.shops.items.ShopItem;
import me.mykindos.betterpvp.shops.shops.services.ShopItemSellService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

@Singleton
@CustomLog
public class ShopListener implements Listener {

    private final ItemRegistry registry;
    private final ItemFactory itemFactory;
    private final ClientManager clientManager;
    private final ShopItemSellService shopItemSellService;
    private final ShopManager shopManager;
    private final Ledger ledger;
    private final Shops plugin;
    /** Runs a payment sent again after the ledger's answer was lost. */
    Executor retryDelay = CompletableFuture.delayedExecutor(30, TimeUnit.SECONDS);

    @Inject
    ShopListener(ItemRegistry registry, ItemFactory itemFactory, ClientManager clientManager,
                        ShopItemSellService shopItemSellService, ShopManager shopManager, Ledger ledger, Shops plugin) {
        this.ledger = ledger;
        this.plugin = plugin;
        this.registry = registry;
        this.itemFactory = itemFactory;
        this.clientManager = clientManager;
        this.shopItemSellService = shopItemSellService;
        this.shopManager = shopManager;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBuyItem(PlayerBuyItemEvent event) {
        int requestedAmount = event.getRequestedAmount();
        int cost = event.getShopItem().getBuyPrice() * requestedAmount;

        if (event.getCurrency() == ShopCurrency.COINS) {
            if (!ledger.isAvailable()) {
                event.cancel("core.ledger.unavailable");
                return;
            }
            if (event.getGamer().getIntProperty(GamerProperty.BALANCE) < cost) {
                event.cancel("shops.purchase.insufficient-funds");
                return;
            }
        } else if (event.getCurrency() == ShopCurrency.BARK) {
            if (!UtilInventory.contains(event.getPlayer(), "progression:tree_bark", cost)) {
                event.cancel("shops.purchase.insufficient-funds");
                return;
            }
        }

        if (event.getPlayer().getInventory().firstEmpty() == -1) {
            event.cancel("shops.purchase.inventory-full");
            return;
        }

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onFinalBuyItem(PlayerBuyItemEvent event) {
        if (event.isCancelled()) {
            UtilMessage.message(event.getPlayer(), "shops.prefix", event.getCancelReason());
            event.getPlayer().playSound(event.getPlayer().getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0F, 0.6F);
            return;
        }

        final IShopItem shopItem = event.getShopItem();
        int amount = event.getRequestedAmount();
        int cost = amount * shopItem.getBuyPrice();
        if (event.getCurrency() == ShopCurrency.COINS) {
            ledger.move(LedgerParty.of(event.getGamer()), LedgerParty.system(LedgerAccounts.SHOP), cost, "shop.buy").thenAccept(receipt -> {
                if (!receipt.isPosted()) {
                    UtilMessage.message(event.getPlayer(), "shops.prefix", receipt.getStatus() == LedgerStatus.INSUFFICIENT_FUNDS
                            ? "shops.purchase.insufficient-funds" : "core.ledger.unavailable");
                    return;
                }
                deliverPurchase(event, amount, cost);
            });
            return;
        }
        if (event.getCurrency() == ShopCurrency.BARK) {
            UtilInventory.remove(event.getPlayer(), "progression:tree_bark", cost);
        }
        deliverPurchase(event, amount, cost);
    }

    private void deliverPurchase(PlayerBuyItemEvent event, int amount, int cost) {
        if (event.getShopItem() instanceof DynamicShopItem dynamicShopItem) {
            setCurrentStockAndNotify(dynamicShopItem, Math.max(0, dynamicShopItem.getCurrentStock() - amount));
        }

        ItemStack boughtItem = shopItemSellService.createShopItemStack(event.getShopItem(), amount);
        final ItemInstance instanceResult = itemFactory.fromItemStack(boughtItem).orElseThrow();
        final ItemStack result = instanceResult.createItemStack();
        UtilItem.insert(event.getPlayer(), result);
        UtilMessage.message(event.getPlayer(), "shops.prefix", "shops.purchase.success",
                Component.text(amount, NamedTextColor.YELLOW),
                Component.text(shopItemSellService.getItemName(event.getShopItem()), NamedTextColor.YELLOW),
                Component.text(NumberFormat.getInstance().format(cost), NamedTextColor.YELLOW),
                Component.text(event.getCurrency().name().toLowerCase(), NamedTextColor.YELLOW));
        log.info("{} purchased {}x {} for {} {}",
                        event.getPlayer().getName(), amount, shopItemSellService.getItemName(event.getShopItem()), cost, event.getCurrency().name().toLowerCase())
                .setAction("SHOP_BUY").addClientContext(event.getPlayer())
                .addContext("ShopItem", shopItemSellService.getItemName(event.getShopItem())).addContext("Amount", amount + "")
                .addContext("Price", cost + "").submit();

        // Log the item purchase with UUID
        instanceResult.getComponent(UUIDProperty.class).ifPresent(uuidProperty -> {
            final UUID uuid = uuidProperty.getUniqueId();
            Player player = event.getPlayer();
            Location location = player.getLocation();
            log.info("{} purchased ({}) at {}", player.getName(), uuid,
                            UtilWorld.locationToString((location))).setAction("ITEM_BUY")
                    .addClientContext(player)
                    .addItemContext(registry, instanceResult)
                    .addLocationContext(location)
                    .submit();
        });

        new FinalPlayerBuyItemEvent(event.getPlayer(), event.getGamer(), event.getShopItem(), event.getItem(), event.getCurrency(), amount, cost).callEvent();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSellItem(PlayerSellItemEvent event) {
        if (event.getShopItem().getSellPrice() == 0) {
            event.cancel("shops.sell.cannot-sell");
            return;
        }
        if (event.getCurrency() == ShopCurrency.COINS && !ledger.isAvailable()) {
            event.cancel("core.ledger.unavailable");
            return;
        }

        int count = 0;
        for (ItemStack content : event.getInventory().getItems()) {
            if (content == null) continue;
            if (shopItemSellService.canSellItem(content, event.getShopItem())) {
                count += content.getAmount();
            }
        }
        if (count < event.getRequestedAmount()) {
            event.cancel("shops.sell.not_enough_items");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onFinalSellItem(PlayerSellItemEvent event) {
        Player player = event.getPlayer();
        ShopItem shopItem = (ShopItem) event.getShopItem();

        if (event.isCancelled()) {
            UtilMessage.message(player, "shops.prefix", event.getCancelReason());
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0F, 0.6F);
            // For staged sells the items live in a VirtualInventory; return them so they are
            // not silently discarded when the menu closes.
            if (event.getInventory() instanceof VirtualInventory virtualInventory) {
                for (int i = 0; i < virtualInventory.getSize(); i++) {
                    ItemStack item = virtualInventory.getItem(i);
                    if (item != null && shopItemSellService.canSellItem(item, shopItem)) {
                        UtilItem.insert(player, item);
                        virtualInventory.setItem(null, i, null);
                    }
                }
            }
            return;
        }

        // Remove matching items from whichever inventory was provided (VirtualInventory or
        // ReferencingInventory), logging UUIDs as we go and capturing a representative stack
        // for the FinalPlayerSellItemEvent. What is taken is kept until the payment is settled.
        Inventory inv = event.getInventory();
        int remaining = event.getRequestedAmount();
        ItemStack representative = null;
        final List<ItemStack> taken = new ArrayList<>();
        for (int i = 0; i < inv.getSize() && remaining > 0; i++) {
            ItemStack item = inv.getItem(i);
            if (item == null || !shopItemSellService.canSellItem(item, shopItem)) continue;
            if (representative == null) representative = item.clone();
            shopItemSellService.logSellUUID(player, item);
            int take = Math.min(item.getAmount(), remaining);
            remaining -= take;
            if (take >= item.getAmount()) {
                taken.add(item);
                inv.setItem(null, i, null);
            } else {
                final ItemStack part = item.clone();
                part.setAmount(take);
                taken.add(part);
                ItemStack reduced = item.clone();
                reduced.setAmount(item.getAmount() - take);
                inv.setItem(null, i, reduced);
            }
        }

        if (remaining > 0) {
            // Items were present at validation time but are gone now, so hand back what was taken
            taken.forEach(item -> UtilItem.insert(player, item));
            UtilMessage.message(player, "shops.prefix", "shops.sell.not_enough_items");
            return;
        }

        final Sale sold = new Sale(player, event, shopItem, representative, taken, event.getRequestedAmount(),
                event.getRequestedAmount() * shopItem.getSellPrice(), shopItemSellService.getItemName(shopItem),
                "shop-sell:" + UUID.randomUUID());
        settle(sold);
    }

    /**
     * Pays for a sale and finishes it once the ledger answers. While the answer is lost the same payment is sent again
     * under the sale's reference, so it lands once. A sale the ledger turns down hands the items back.
     */
    private void settle(Sale sale) {
        final Movement payment = new Movement(LedgerParty.system(LedgerAccounts.SHOP), LedgerParty.of(sale.event.getGamer()),
                sale.earned, "shop.sell");
        ledger.post(List.of(payment), sale.reference).thenAccept(receipt -> {
            switch (receipt.getStatus()) {
                case POSTED -> complete(sale);
                case UNAVAILABLE -> {
                    if (!sale.waiting) {
                        sale.waiting = true;
                        UtilMessage.message(sale.player, "shops.prefix", "core.ledger.unavailable");
                    }
                    CompletableFuture.runAsync(() -> settle(sale), retryDelay);
                }
                default -> {
                    log.error("{} sold {}x {} but the ledger refused their {} coins: {}", sale.player.getName(),
                            sale.amount, sale.itemName, sale.earned, receipt.getStatus()).submit();
                    handBack(sale);
                }
            }
        });
    }

    /**
     * Returns a turned-down sale's items to the seller. One who logged off while the payment was settling gets them in
     * their reward box, since items put in a logged-off player's inventory are lost.
     */
    private void handBack(Sale sale) {
        final UUID seller = sale.player.getUniqueId();
        final Player online = Bukkit.getPlayer(seller);
        if (online != null) {
            sale.taken.forEach(item -> UtilItem.insert(online, item));
            UtilMessage.message(online, "shops.prefix", "core.ledger.unavailable");
            return;
        }
        clientManager.search().offline(seller).thenAcceptAsync(client -> {
            if (client.isEmpty()) {
                log.error("Could not return {}x {} to {}, who left before their sale was turned down", sale.amount,
                        sale.itemName, seller).submit();
                return;
            }
            final RewardBox box = clientManager.getSqlLayer().getRewardBox(client.get());
            box.getContents().addAll(sale.taken);
            clientManager.getSqlLayer().updateClientRewards(client.get(), box);
        }).exceptionally(failure -> {
            log.error("Could not return {}x {} to {}'s reward box", sale.amount, sale.itemName, seller, failure)
                    .submit();
            return null;
        });
    }

    private void complete(Sale sale) {
        if (sale.shopItem instanceof DynamicShopItem dynamicShopItem) {
            setCurrentStockAndNotify(dynamicShopItem, Math.min(dynamicShopItem.getMaxStock(),
                    dynamicShopItem.getCurrentStock() + sale.amount));
        }

        final String currency = sale.event.getCurrency().name().toLowerCase();
        UtilMessage.message(sale.player, "shops.prefix", "shops.sell.success",
                Component.text(sale.amount, NamedTextColor.YELLOW),
                Component.text(sale.itemName, NamedTextColor.YELLOW),
                Component.text(UtilFormat.formatNumber(sale.earned), NamedTextColor.YELLOW),
                Component.text(currency, NamedTextColor.YELLOW));

        log.info("{} sold {}x {} for {} {}", sale.player.getName(), sale.amount, sale.itemName, sale.earned, currency)
                .setAction("SHOP_SELL").addClientContext(sale.player)
                .addContext("ShopItem", sale.itemName).addContext("Amount", sale.amount + "")
                .addContext("Price", sale.earned + "").submit();

        new FinalPlayerSellItemEvent(sale.player, sale.event.getGamer(), sale.event.getShopItem(), sale.representative,
                sale.event.getCurrency(), sale.amount, sale.earned).callEvent();
    }

    /** A sale whose items are taken and whose payment is still to be settled. */
    @RequiredArgsConstructor
    private static final class Sale {
        private final Player player;
        private final PlayerSellItemEvent event;
        private final ShopItem shopItem;
        private final ItemStack representative;
        private final List<ItemStack> taken;
        private final int amount;
        private final int earned;
        private final String itemName;
        private final String reference;
        /** Whether the player was told the payment is waiting on the ledger. */
        private boolean waiting;
    }

    @UpdateEvent(delay = 180_000) // 3 minutes
    public void updateDynamicPrices() {
        List<DynamicShopItem> dynamicShopItems = new ArrayList<>();
        shopManager.getShopItems().get().values().forEach(shopItems -> {
            shopItems.forEach(shopItem -> {
                if (shopItem instanceof DynamicShopItem dynamicShopItem) {
                    dynamicShopItems.add(dynamicShopItem);
                }
            });
        });

        shopManager.getShopItemRepository().updateStock(dynamicShopItems);
    }

    @UpdateEvent(delay = 3_600_000) // 1 hour
    public void refreshStocks() {
        // Every server runs this, so the shared stock drifts only where no other server drifted it this hour. The
        // guard is under an hour so a timer running a little early still finds the stock due.
        shopManager.getShopItemRepository().driftStock(System.currentTimeMillis(), TimeUnit.MINUTES.toMillis(50))
                .thenAccept(drifted -> UtilServer.runTask(plugin, () -> loadDrifted(drifted)))
                .exceptionally(ex -> {
                    log.error("Failed to drift dynamic shop stock", ex).submit();
                    return null;
                });

        UtilMessage.broadcast("shops.prefix", "shops.dynamic_prices.updated",
                Component.text("This means that buy / sell prices on farming items have been adjusted to reflect the current market.", NamedTextColor.GRAY));
    }

    private void loadDrifted(Map<Integer, Integer> drifted) {
        shopManager.getShopItems().get().values().forEach(shopItems -> shopItems.forEach(shopItem -> {
            if (shopItem instanceof DynamicShopItem dynamicShopItem && drifted.containsKey(dynamicShopItem.getId())) {
                final int oldBuyPrice = dynamicShopItem.getBuyPrice();
                final int oldSellPrice = dynamicShopItem.getSellPrice();
                dynamicShopItem.loadStock(drifted.get(dynamicShopItem.getId()));
                if (oldBuyPrice != dynamicShopItem.getBuyPrice() || oldSellPrice != dynamicShopItem.getSellPrice()) {
                    shopManager.notifyDynamicPriceChanged(dynamicShopItem);
                }
            }
        }));
    }

    private void setCurrentStockAndNotify(DynamicShopItem shopItem, int currentStock) {
        int oldBuyPrice = shopItem.getBuyPrice();
        int oldSellPrice = shopItem.getSellPrice();
        shopItem.setCurrentStock(currentStock);
        if (oldBuyPrice != shopItem.getBuyPrice() || oldSellPrice != shopItem.getSellPrice()) {
            shopManager.notifyDynamicPriceChanged(shopItem);
        }
    }

}
