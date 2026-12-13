package me.mykindos.betterpvp.core.client.stats.listeners;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.core.item.ItemStat;
import me.mykindos.betterpvp.core.components.shops.events.FinalPlayerBuyItemEvent;
import me.mykindos.betterpvp.core.components.shops.events.FinalPlayerSellItemEvent;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.attunement.PlayerAttuneItemEvent;
import me.mykindos.betterpvp.core.item.reforging.PlayerReforgeItemEvent;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Item stats: reforging and attuning an item count once each, and buying or selling counts the items and the money.
 */
class ItemStatListenerTest {

    private final ClientManager clients = mock(ClientManager.class);
    private final ItemStatListener listener = new ItemStatListener(clients);
    private final Player player = mock(Player.class);
    private ItemStack sword;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        sword = new ItemStack(Material.IRON_SWORD);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Reforging and attuning each count once against the item")
    void reforgeAndAttune() {
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getItemStack()).thenReturn(sword);
        final PlayerReforgeItemEvent reforge = mock(PlayerReforgeItemEvent.class);
        when(reforge.getPlayer()).thenReturn(player);
        when(reforge.getItemInstance()).thenReturn(instance);
        final PlayerAttuneItemEvent attune = mock(PlayerAttuneItemEvent.class);
        when(attune.getPlayer()).thenReturn(player);
        when(attune.getItemInstance()).thenReturn(instance);

        listener.onItemReforge(reforge);
        listener.onItemAttune(attune);

        verify(clients).incrementStat(player, stat(ItemStat.Action.REFORGE), 1L);
        verify(clients).incrementStat(player, stat(ItemStat.Action.ATTUNE), 1L);
    }

    @Test
    @DisplayName("Buying and selling count how many items changed hands and how much was paid")
    void buyAndSell() {
        final FinalPlayerBuyItemEvent buy = mock(FinalPlayerBuyItemEvent.class);
        when(buy.getPlayer()).thenReturn(player);
        when(buy.getItem()).thenReturn(sword);
        when(buy.getCount()).thenReturn(3);
        when(buy.getTotalAmount()).thenReturn(450.0);
        final FinalPlayerSellItemEvent sell = mock(FinalPlayerSellItemEvent.class);
        when(sell.getPlayer()).thenReturn(player);
        when(sell.getItem()).thenReturn(sword);
        when(sell.getCount()).thenReturn(2);
        when(sell.getTotalAmount()).thenReturn(120.0);

        listener.onPlayerBuy(buy);
        listener.onPlayerSell(sell);

        verify(clients).incrementStat(player, stat(ItemStat.Action.BUY_COUNT), 3L);
        verify(clients).incrementStat(player, stat(ItemStat.Action.BUY_AMOUNT), 450.0);
        verify(clients).incrementStat(player, stat(ItemStat.Action.SELL_COUNT), 2L);
        verify(clients).incrementStat(player, stat(ItemStat.Action.SELL_AMOUNT), 120.0);
    }

    private ItemStat stat(ItemStat.Action action) {
        return ItemStat.builder().itemStack(sword).action(action).build();
    }
}
