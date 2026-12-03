package me.mykindos.betterpvp.core.framework.economy;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.framework.economy.ledger.InProcessLedger;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A player who dies drops a share of their coins, taken from their balance and put on the ground as one coin item. */
class CoinDeathListenerTest {

    private final List<LedgerPosting> journal = new ArrayList<>();
    private final Ledger ledger = new InProcessLedger(journal::add);
    @SuppressWarnings("unchecked")
    private final TypedConfig<CoinDropConfig> config = mock(TypedConfig.class);
    private ServerMock server;
    private PlayerMock player;
    private Gamer gamer;
    private CoinDeathListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        server.addSimpleWorld("world");
        player = server.addPlayer();
        gamer = mock(Gamer.class);
        when(gamer.getUniqueId()).thenReturn(player.getUniqueId());
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clients.search().online(player).getGamer()).thenReturn(gamer);
        when(config.get()).thenReturn(new CoinDropConfig(true, 0.10));
        // MockBukkit can't build the real coin item, so the drop is a plain stack carrying the same amount
        listener = spy(new CoinDeathListener(clients, ledger, config));
        doAnswer(invocation -> coin(invocation.getArgument(0))).when(listener).generateDrops(anyInt());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aDeathTakesTheShareFromTheBalanceAndDropsItAsCoins() {
        when(gamer.getBalance()).thenReturn(1_000);

        die();

        verify(gamer).saveProperty(GamerProperty.BALANCE, 900);
        assertEquals(1, journal.size());
        assertEquals(LedgerAccounts.WORLD, journal.get(0).getEntries().get(0).getTo());
        assertEquals(OptionalInt.of(100), CoinItem.getCoinAmount(droppedCoin()));
    }

    @Test
    void nothingDropsWhenDeathDropsAreOff() {
        when(gamer.getBalance()).thenReturn(1_000);
        when(config.get()).thenReturn(new CoinDropConfig(false, 0.10));

        die();

        assertTrue(journal.isEmpty());
        assertTrue(droppedItems().isEmpty());
    }

    @Test
    void aPlayerWithTooFewCoinsToDropLosesNothing() {
        when(gamer.getBalance()).thenReturn(5);

        die();

        assertTrue(journal.isEmpty());
        verify(gamer, never()).saveProperty(GamerProperty.BALANCE, 5);
        assertTrue(droppedItems().isEmpty());
    }

    @Test
    void aBonusFromTheDropEventRaisesTheShare() {
        when(gamer.getBalance()).thenReturn(1_000);
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onDrop(CoinDropEvent event) {
                event.setPercentageBonus(0.15);
            }
        }, MockBukkit.createMockPlugin());

        die();

        verify(gamer).saveProperty(GamerProperty.BALANCE, 750);
        assertEquals(OptionalInt.of(250), CoinItem.getCoinAmount(droppedCoin()));
    }

    private void die() {
        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getPlayer()).thenReturn(player);
        listener.onPlayerDeath(death);
    }

    private static ItemStack coin(int amount) {
        final ItemStack stack = new ItemStack(Material.GOLD_NUGGET);
        stack.editMeta(meta -> meta.getPersistentDataContainer().set(CoreNamespaceKeys.COIN_AMOUNT,
                PersistentDataType.INTEGER, amount));
        return stack;
    }

    private List<Item> droppedItems() {
        return server.getWorld("world").getEntitiesByClass(Item.class).stream().toList();
    }

    private ItemStack droppedCoin() {
        final List<Item> items = droppedItems();
        assertEquals(1, items.size());
        return items.get(0).getItemStack();
    }

}
