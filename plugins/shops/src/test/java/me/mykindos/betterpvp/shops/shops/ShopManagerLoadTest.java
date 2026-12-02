package me.mykindos.betterpvp.shops.shops;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.shops.IShopItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.shops.shops.items.ShopItemRepository;
import me.mykindos.betterpvp.shops.shops.services.ShopItemSellService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Loading the shop items is something a caller can wait on, and a load that fails leaves the shops as they were. */
class ShopManagerLoadTest {

    private final ShopItemRepository repository = mock(ShopItemRepository.class);
    private final IShopItem cobblestone = mock(IShopItem.class);

    private ShopManager manager() {
        return new ShopManager(repository, mock(ShopItemSellService.class), mock(ItemFactory.class), mock(ClientManager.class));
    }

    @Test
    void theLoadCanBeWaitedOn() {
        final CompletableFuture<Map<String, List<IShopItem>>> reading = new CompletableFuture<>();
        when(repository.getAllShopItems()).thenReturn(reading);
        final ShopManager manager = manager();

        reading.complete(Map.of("Block Merchant", List.of(cobblestone)));

        manager.whenLoaded().join();
        assertEquals(List.of(cobblestone), manager.getShopItems("Block Merchant"));
    }

    @Test
    void aFailedLoadKeepsTheItemsAndSaysWhy() {
        when(repository.getAllShopItems())
                .thenReturn(CompletableFuture.completedFuture(Map.of("Block Merchant", List.of(cobblestone))))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("database down")));
        final ShopManager manager = manager();

        manager.loadShopItems();

        final CompletionException failure = assertThrows(CompletionException.class, () -> manager.whenLoaded().join());
        assertEquals("database down", failure.getCause().getMessage());
        assertEquals(List.of(cobblestone), manager.getShopItems("Block Merchant"));
    }
}
