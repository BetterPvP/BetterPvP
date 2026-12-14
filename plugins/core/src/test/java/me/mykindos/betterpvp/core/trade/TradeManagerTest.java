package me.mykindos.betterpvp.core.trade;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Asking for trades, and how a live trade settles, times out or ends with both escrows handed back. */
class TradeManagerTest {

    private final TradeFixture fixture = new TradeFixture();
    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private Gamer aliceGamer;
    private Gamer bobGamer;
    private TradeManager manager;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        aliceGamer = fixture.gamer(alice, 100);
        bobGamer = fixture.gamer(bob, 100);
        @SuppressWarnings("unchecked") final TypedConfig<TradeConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new TradeConfig(120, 5, 60));
        manager = new TradeManager(mock(Core.class), new TradeSettlement(fixture.clientManager), fixture.clientManager,
                mock(TradeCurrencyRegistry.class), mock(SceneInteractionRegistry.class), config);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aRequestIsHeldOnceAndDismissingItTellsTheRequesterItEnded() {
        final AtomicReference<Boolean> ended = new AtomicReference<>();
        manager.addWaiter(alice.getUniqueId(), ended::set);

        manager.request(alice, bob);
        manager.request(alice, bob);

        assertTrue(manager.hasRequested(alice.getUniqueId(), bob.getUniqueId()));
        assertEquals(1, manager.getIncomingRequests(bob.getUniqueId()).size());

        manager.dismissRequest(bob.getUniqueId(), alice.getUniqueId());

        assertFalse(manager.hasRequested(alice.getUniqueId(), bob.getUniqueId()));
        assertEquals(Boolean.FALSE, ended.get(), "ended, not timed out");
    }

    @Test
    void aRequestToSomeoneWhoLeftLapses() {
        final AtomicReference<Boolean> ended = new AtomicReference<>();
        manager.addWaiter(alice.getUniqueId(), ended::set);
        manager.request(alice, bob);

        bob.disconnect();
        manager.tick();

        assertTrue(manager.getIncomingRequests(bob.getUniqueId()).isEmpty());
        assertEquals(Boolean.TRUE, ended.get());
    }

    @Test
    void onlyPlayersAtTheBrokerAndNotTradingAreOfferedAsTraders() {
        manager.addBrowser(alice.getUniqueId(), () -> { });
        manager.addBrowser(bob.getUniqueId(), () -> { });

        assertEquals(List.of(bob), manager.getAvailableTraders(alice.getUniqueId()));

        live(new TradeSession(bob.getUniqueId(), UUID.randomUUID(), 60_000, 5_000));
        assertTrue(manager.getAvailableTraders(alice.getUniqueId()).isEmpty());
    }

    @Test
    void cancellingHandsBothEscrowsBackToTheirOwners() {
        final TradeSession session = live(new TradeSession(alice.getUniqueId(), bob.getUniqueId(), 60_000, 5_000));
        session.getInitiator().getItems().setItem(null, 0, new ItemStack(Material.DIAMOND, 2));
        session.getTarget().getItems().setItem(null, 0, new ItemStack(Material.EMERALD, 4));

        manager.cancel(session, TradeCancelReason.CANCELLED);
        manager.cancel(session, TradeCancelReason.CANCELLED);

        assertTrue(alice.getInventory().contains(Material.DIAMOND, 2));
        assertTrue(bob.getInventory().contains(Material.EMERALD, 4));
        assertFalse(alice.getInventory().contains(Material.EMERALD));
        assertEquals(TradeState.CANCELLED, session.getState());
        assertNull(manager.getSession(alice.getUniqueId()));
    }

    @Test
    void aTradeWhoseCountdownRanOutSettlesOnTheNextTick() {
        final TradeSession session = live(new TradeSession(alice.getUniqueId(), bob.getUniqueId(), 60_000, 0));
        session.getInitiator().getItems().setItem(null, 0, new ItemStack(Material.DIAMOND));
        session.getTarget().setCurrency(fixture.coins, 25);
        manager.accept(session, alice.getUniqueId());
        manager.accept(session, bob.getUniqueId());

        manager.tick();

        assertEquals(TradeState.SETTLED, session.getState());
        assertTrue(bob.getInventory().contains(Material.DIAMOND));
        assertEquals(125, fixture.coins.of(aliceGamer));
        assertEquals(75, fixture.coins.of(bobGamer));
        assertNull(manager.getSession(bob.getUniqueId()));
    }

    @Test
    void aNegotiationThatRunsOutOfTimeIsCancelled() {
        final TradeSession session = live(new TradeSession(alice.getUniqueId(), bob.getUniqueId(), 0, 5_000));
        session.getInitiator().getItems().setItem(null, 0, new ItemStack(Material.DIAMOND));

        manager.tick();

        assertEquals(TradeState.CANCELLED, session.getState());
        assertTrue(alice.getInventory().contains(Material.DIAMOND));
    }

    @Test
    void aPlayerWhoLeavesEndsTheirTradeWithTheirItemsBack() {
        final TradeSession session = live(new TradeSession(alice.getUniqueId(), bob.getUniqueId(), 60_000, 5_000));
        session.getTarget().getItems().setItem(null, 0, new ItemStack(Material.EMERALD));

        manager.clear(bob.getUniqueId(), TradeCancelReason.DISCONNECTED);

        assertEquals(TradeState.CANCELLED, session.getState());
        assertTrue(bob.getInventory().contains(Material.EMERALD));
    }

    @Test
    void shuttingDownEndsEveryTrade() {
        final TradeSession session = live(new TradeSession(alice.getUniqueId(), bob.getUniqueId(), 60_000, 5_000));

        manager.cancelAll();

        assertEquals(TradeState.CANCELLED, session.getState());
    }

    /** Puts {@code session} into the manager as accepting a request would, without opening its windows. */
    @SuppressWarnings("unchecked")
    private TradeSession live(TradeSession session) {
        try {
            final Field field = TradeManager.class.getDeclaredField("sessions");
            field.setAccessible(true);
            final Map<UUID, TradeSession> sessions = (Map<UUID, TradeSession>) field.get(manager);
            sessions.put(session.getInitiator().getPlayer(), session);
            sessions.put(session.getTarget().getPlayer(), session);
            return session;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
