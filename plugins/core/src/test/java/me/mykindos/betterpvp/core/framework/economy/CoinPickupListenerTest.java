package me.mykindos.betterpvp.core.framework.economy;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.framework.economy.ledger.LostAnswerTransport;
import me.mykindos.betterpvp.core.framework.economy.ledger.ServiceLedger;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerTransport;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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
    /** Retries after a lost answer, held until the test runs them. */
    private final List<Runnable> retries = new ArrayList<>();
    private CoinPickupListener listener;

    @BeforeEach
    void setUp() {
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getUniqueId()).thenReturn(playerId);
        when(clients.search().online(player).getGamer()).thenReturn(gamer);
        when(player.isOnline()).thenReturn(false);
        listener = new CoinPickupListener(clients, service.ledger(retries::add));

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
    void aCoinWhoseCreditIsUnconfirmedStaysOnTheGroundUntilTheLedgerAnswers() {
        service.loseAnswers = 1;

        listener.onPlayerPickup(new EntityPickupItemEvent(player, coin, 0));

        // The coins may have landed, but the item is still there until the ledger says so
        verify(coin, never()).remove();
        retry();
        verify(coin).remove();
        assertEquals(5, service.balance(LedgerAccounts.player(playerId)));
    }

    @Test
    void pickingTheSameCoinAgainCreditsItOnce() {
        service.loseAnswers = 1;
        listener.onPlayerPickup(new EntityPickupItemEvent(player, coin, 0));
        listener.onPlayerPickup(new EntityPickupItemEvent(player, coin, 0));

        retry();

        verify(coin, times(1)).remove();
        assertEquals(5, service.balance(LedgerAccounts.player(playerId)));
    }

    private void retry() {
        final List<Runnable> due = List.copyOf(retries);
        retries.clear();
        due.forEach(Runnable::run);
    }

    @Test
    void aHopperCannotTakeACoin() {
        final InventoryPickupItemEvent event = new InventoryPickupItemEvent(mock(Inventory.class), coin);

        listener.onBlockPickup(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void onlyAPlayerCanPickUpACoin() {
        final EntityPickupItemEvent event = new EntityPickupItemEvent(mock(Zombie.class), coin, 0);

        listener.onPlayerPickup(event);

        assertTrue(event.isCancelled());
        assertEquals(0, service.postings());
    }

    @Test
    void aPickupSomethingElseCancelledIsLeftAlone() {
        final EntityPickupItemEvent event = new EntityPickupItemEvent(player, coin, 0);
        event.setCancelled(true);

        listener.onPlayerPickup(event);

        assertEquals(0, service.postings());
    }

    @Test
    void anItemThatIsNotACoinIsPickedUpAsUsual() {
        final ItemStack plain = mock(ItemStack.class);
        final Item item = mock(Item.class);
        when(item.getItemStack()).thenReturn(plain);
        final EntityPickupItemEvent event = new EntityPickupItemEvent(player, item, 0);

        listener.onPlayerPickup(event);

        assertFalse(event.isCancelled());
        assertEquals(0, service.postings());
    }

    @Test
    void whileTheLedgerIsDownACoinStaysOnTheGround() {
        final LedgerTransport down = mock(LedgerTransport.class);
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        final CoinPickupListener offline = new CoinPickupListener(clients, new ServiceLedger(down, Runnable::run));
        final EntityPickupItemEvent event = new EntityPickupItemEvent(player, coin, 0);

        offline.onPlayerPickup(event);

        assertTrue(event.isCancelled());
        verify(down, never()).ask(anyString(), anyMap());
        verify(coin, never()).remove();
    }

    @Test
    void anOnlinePlayerIsToldOfTheCoinsTheyGot() {
        final Gamer gamer = mock(Gamer.class, RETURNS_DEEP_STUBS);
        when(gamer.getUniqueId()).thenReturn(playerId);
        when(gamer.getPlayer()).thenReturn(player);
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clients.search().online(player).getGamer()).thenReturn(gamer);
        when(player.isOnline()).thenReturn(true);

        new CoinPickupListener(clients, service.ledger()).onPlayerPickup(new EntityPickupItemEvent(player, coin, 0));

        verify(coin).remove();
        verify(gamer.getActionBar()).add(eq(5), any());
    }
}
