package me.mykindos.betterpvp.core.trade;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The swap: everything that could refuse it is checked first, and a trade that fails moves nothing. */
class TradeSettlementTest {

    private final TradeFixture fixture = new TradeFixture();
    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private Gamer aliceGamer;
    private Gamer bobGamer;
    private TradeSettlement settlement;
    private TradeSession session;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        aliceGamer = fixture.gamer(alice, 100);
        bobGamer = fixture.gamer(bob, 100);
        settlement = new TradeSettlement(fixture.clientManager);
        session = new TradeSession(alice.getUniqueId(), bob.getUniqueId(), 60_000, 0);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void bothSidesGetWhatTheOtherPutUp() {
        session.getInitiator().getItems().setItem(null, 0, new ItemStack(Material.DIAMOND, 3));
        session.getInitiator().setCurrency(fixture.coins, 40);
        session.getTarget().getItems().setItem(null, 0, new ItemStack(Material.EMERALD, 5));

        assertNull(settlement.settle(session).join());

        assertTrue(bob.getInventory().contains(Material.DIAMOND, 3));
        assertTrue(alice.getInventory().contains(Material.EMERALD, 5));
        assertEquals(60, fixture.coins.of(aliceGamer));
        assertEquals(140, fixture.coins.of(bobGamer));
        assertEquals(TradeState.SETTLED, session.getState());
        assertTrue(session.getInitiator().isEmpty() || session.getInitiator().getOccupiedSlots() == 0);
    }

    @Test
    void anOfferBeyondABalanceMovesNothing() {
        session.getInitiator().getItems().setItem(null, 0, new ItemStack(Material.DIAMOND));
        session.getTarget().setCurrency(fixture.coins, 500);

        assertEquals(TradeCancelReason.INSUFFICIENT_FUNDS, settlement.settle(session).join());

        assertEquals(100, fixture.coins.of(aliceGamer));
        assertEquals(100, fixture.coins.of(bobGamer));
        assertEquals(1, session.getInitiator().getOccupiedSlots(), "the escrow is still held");
    }

    @Test
    void aTraderWithoutRoomForWhatTheyGetMovesNothing() {
        for (int slot = 0; slot < 36; slot++) {
            alice.getInventory().setItem(slot, new ItemStack(Material.DIRT));
        }
        session.getTarget().getItems().setItem(null, 0, new ItemStack(Material.EMERALD));
        session.getInitiator().setCurrency(fixture.coins, 10);

        assertEquals(TradeCancelReason.NO_SPACE, settlement.settle(session).join());

        assertEquals(100, fixture.coins.of(aliceGamer));
        assertEquals(1, session.getTarget().getOccupiedSlots());
    }

    @Test
    void aPaymentThatFailsPartWayMovesBackTheOnesThatLanded() {
        session.getInitiator().setCurrency(fixture.coins, 30);
        session.getTarget().setCurrency(fixture.coins, 20);
        // Alice's payment lands, Bob's is refused
        fixture.coins.refuseTransfer = 2;

        assertEquals(TradeCancelReason.INSUFFICIENT_FUNDS, settlement.settle(session).join());

        assertEquals(100, fixture.coins.of(aliceGamer));
        assertEquals(100, fixture.coins.of(bobGamer));
        assertEquals(TradeState.ACKNOWLEDGING, session.getState(), "back from settling, for the manager to cancel");
    }

    @Test
    void aTraderWhoLeftEndsTheTradeWithNothingMoved() {
        session.getInitiator().setCurrency(fixture.coins, 30);
        bob.disconnect();

        assertEquals(TradeCancelReason.DISCONNECTED, settlement.settle(session).join());
        assertEquals(100, fixture.coins.of(aliceGamer));
    }
}
