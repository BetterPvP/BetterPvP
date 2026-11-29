package me.mykindos.betterpvp.core.framework.economy;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.framework.economy.ledger.LostAnswerTransport;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A coin on the ground is either still there or in the player's balance, whatever the ledger answers. */
class CoinPickupListenerTest {

    private final UUID playerId = UUID.randomUUID();
    private final LostAnswerTransport service = new LostAnswerTransport();
    private final Item coin = mock(Item.class);
    private final Player player = mock(Player.class);
    private CoinPickupListener listener;

    @BeforeEach
    void setUp() {
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getUniqueId()).thenReturn(playerId);
        when(clients.search().online(player).getGamer()).thenReturn(gamer);
        when(player.isOnline()).thenReturn(false);
        listener = new CoinPickupListener(clients, service.ledger());

        final ItemStack stack = mock(ItemStack.class);
        final ItemMeta meta = mock(ItemMeta.class);
        final PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(stack.hasItemMeta()).thenReturn(true);
        when(stack.getItemMeta()).thenReturn(meta);
        when(meta.getPersistentDataContainer()).thenReturn(data);
        when(data.has(CoreNamespaceKeys.COIN_AMOUNT, PersistentDataType.INTEGER)).thenReturn(true);
        when(data.get(CoreNamespaceKeys.COIN_AMOUNT, PersistentDataType.INTEGER)).thenReturn(5);
        when(coin.getItemStack()).thenReturn(stack);
        when(coin.getUniqueId()).thenReturn(UUID.randomUUID());
    }

    @Test
    void aCoinWhoseCreditIsUnconfirmedStaysOnTheGround() {
        service.loseAnswers = Integer.MAX_VALUE;

        listener.onPlayerPickup(new EntityPickupItemEvent(player, coin, 0));

        // The coins may have landed, but the item is still there to be picked up again
        verify(coin, never()).remove();
    }

    @Test
    void pickingTheSameCoinAgainCreditsItOnce() {
        service.loseAnswers = Integer.MAX_VALUE;
        listener.onPlayerPickup(new EntityPickupItemEvent(player, coin, 0));

        service.loseAnswers = 0;
        listener.onPlayerPickup(new EntityPickupItemEvent(player, coin, 0));

        verify(coin, times(1)).remove();
        assertEquals(5, service.balance(LedgerAccounts.player(playerId)));
    }
}
