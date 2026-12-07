package me.mykindos.betterpvp.shops.shops.listeners;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.rewards.RewardBox;
import me.mykindos.betterpvp.core.components.shops.ShopCurrency;
import me.mykindos.betterpvp.core.components.shops.events.PlayerSellItemEvent;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.core.framework.economy.ledger.Movement;
import me.mykindos.betterpvp.core.inventory.inventory.Inventory;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import me.mykindos.betterpvp.shops.shops.items.DynamicShopItem;
import me.mykindos.betterpvp.shops.shops.services.ShopItemSellService;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Items taken for a sale are paid for, or handed back once the ledger says no payment landed. */
class ShopSellPaymentTest {

    private final ControlledLedger ledger = new ControlledLedger();
    private final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
    private final PlayerInventory pocket = mock(PlayerInventory.class);
    private final DynamicShopItem diamonds = mock(DynamicShopItem.class);
    private final ItemStack stack = mock(ItemStack.class);
    private final UUID seller = UUID.randomUUID();
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private ShopListener listener;
    private PlayerSellItemEvent sale;

    @BeforeAll
    static void server() throws ReflectiveOperationException {
        if (Bukkit.getServer() == null) {
            final Server server = mock(Server.class, RETURNS_DEEP_STUBS);
            when(server.getPluginManager()).thenReturn(mock(PluginManager.class));
            // setServer would boot Paper's build info, which a plugin's test classpath can't
            final Field field = Bukkit.class.getDeclaredField("server");
            field.setAccessible(true);
            field.set(null, server);
        }
    }

    @BeforeEach
    void setUp() {
        when(player.getInventory()).thenReturn(pocket);
        when(player.getUniqueId()).thenReturn(seller);
        when(Bukkit.getServer().getPlayer(seller)).thenReturn(player);
        final ShopItemSellService sells = mock(ShopItemSellService.class);
        when(sells.canSellItem(any(), any())).thenReturn(true);
        when(sells.getItemName(any())).thenReturn("Diamond");
        when(diamonds.getSellPrice()).thenReturn(10);
        when(diamonds.getMaxStock()).thenReturn(1_000);
        when(stack.getAmount()).thenReturn(5);
        when(stack.clone()).thenReturn(stack);

        final Inventory storage = mock(Inventory.class);
        when(storage.getSize()).thenReturn(1);
        when(storage.getItem(0)).thenReturn(stack);

        listener = new ShopListener(mock(ItemRegistry.class), mock(ItemTrail.class), mock(ItemFactory.class), clients, sells,
                mock(ShopManager.class), ledger, mock(Shops.class));
        sale = new PlayerSellItemEvent(player, mock(Gamer.class), diamonds, storage, ShopCurrency.COINS);
        sale.setRequestedAmount(5);
    }

    @Test
    void aSaleStillWaitingOnTheLedgerChangesNoStockAndKeepsTheItems() {
        listener.onFinalSellItem(sale);

        assertNotNull(ledger.stillWaiting, "the seller is told when the payment is still going through");
        verify(diamonds, never()).setCurrentStock(anyInt());
        verify(pocket, never()).addItem(any(ItemStack[].class));
    }

    @Test
    void aSaleTheLedgerTurnsDownHandsTheItemsBack() {
        listener.onFinalSellItem(sale);
        ledger.answer(LedgerStatus.INVALID);

        verify(pocket).addItem(stack);
        verify(diamonds, never()).setCurrentStock(anyInt());
    }

    @Test
    void aSaleTurnedDownAfterTheSellerLeftPutsTheItemsInTheirRewardBox() {
        final Client client = mock(Client.class);
        final RewardBox box = new RewardBox();
        when(clients.search().offline(seller)).thenReturn(CompletableFuture.completedFuture(Optional.of(client)));
        when(clients.getSqlLayer().getRewardBox(client)).thenReturn(box);
        when(clients.getSqlLayer().updateClientRewards(client, box)).thenReturn(CompletableFuture.completedFuture(1));

        listener.onFinalSellItem(sale);
        when(Bukkit.getServer().getPlayer(seller)).thenReturn(null);
        ledger.answer(LedgerStatus.INVALID);

        verify(clients.getSqlLayer(), timeout(2_000)).updateClientRewards(client, box);
        assertEquals(List.of(stack), box.getContents());
        verify(pocket, never()).addItem(any(ItemStack[].class));
    }

    @Test
    void aSaleTheLedgerCouldNotBeAskedAboutHandsTheItemsBack() {
        listener.onFinalSellItem(sale);
        ledger.answer(LedgerStatus.UNAVAILABLE);

        verify(pocket).addItem(stack);
        verify(diamonds, never()).setCurrentStock(anyInt());
    }

    @Test
    void aPaidSaleRaisesTheStockAndKeepsTheItems() {
        listener.onFinalSellItem(sale);
        ledger.answer(LedgerStatus.POSTED);

        verify(diamonds).setCurrentStock(anyInt());
        verify(pocket, never()).addItem(any(ItemStack[].class));
    }

    /** Holds each posting until the test answers it, the oldest first. */
    private static final class ControlledLedger implements Ledger {

        private final List<CompletableFuture<LedgerReceipt>> pending = new CopyOnWriteArrayList<>();
        private volatile Runnable stillWaiting;

        void answer(LedgerStatus status) {
            pending.stream().filter(future -> !future.isDone()).findFirst()
                    .ifPresent(future -> future.complete(LedgerReceipt.of(status)));
        }

        @Override
        public @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements, @Nullable String reference) {
            final CompletableFuture<LedgerReceipt> future = new CompletableFuture<>();
            pending.add(future);
            return future;
        }

        @Override
        public @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements, @Nullable String reference,
                                                              @Nullable Runnable stillWaiting) {
            this.stillWaiting = stillWaiting;
            return post(movements, reference);
        }

        @Override
        public @NotNull CompletableFuture<LedgerReceipt> open(@NotNull LedgerParty party) {
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.POSTED));
        }

        @Override
        public boolean isAvailable() {
            return true;
        }
    }
}
