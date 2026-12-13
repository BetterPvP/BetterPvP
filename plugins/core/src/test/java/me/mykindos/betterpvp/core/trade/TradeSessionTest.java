package me.mykindos.betterpvp.core.trade;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When a trade may change and when it may settle: nobody can accept a deal and then have it altered under them. */
class TradeSessionTest {

    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();
    private final TradeFixture.Coins coins = new TradeFixture.Coins();

    @BeforeEach
    void setUp() {
        // Each offer's escrow is an inventory, which needs a server
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void bothSidesAcceptingFreezesTheOffersAndStartsTheCountdown() {
        final TradeSession session = new TradeSession(alice, bob, 60_000, 5_000);

        session.accept(alice);
        assertEquals(TradeState.NEGOTIATING, session.getState(), "one side alone only records intent");

        session.accept(bob);
        assertEquals(TradeState.ACKNOWLEDGING, session.getState());
        assertTrue(session.getAcknowledgeRemaining() > 0);
        assertFalse(session.isReadyToSettle(), "not until the countdown runs out");
    }

    @Test
    void anyChangeClearsBothAcceptancesAndStopsTheCountdown() {
        final TradeSession session = new TradeSession(alice, bob, 60_000, 5_000);
        session.accept(alice);
        session.accept(bob);
        session.setNudgedBy(alice);

        session.markChanged();

        assertEquals(TradeState.NEGOTIATING, session.getState());
        assertFalse(session.getInitiator().isAccepted());
        assertFalse(session.getTarget().isAccepted());
        assertEquals(null, session.getNudgedBy(), "a change answers a request for more");
        assertEquals(0, session.getAcknowledgeRemaining());
    }

    @Test
    void eitherSideCanBackOutOfTheCountdown() {
        final TradeSession session = new TradeSession(alice, bob, 60_000, 5_000);
        session.accept(alice);
        session.accept(bob);

        session.withdrawAcceptance(bob);

        assertEquals(TradeState.NEGOTIATING, session.getState());
        assertTrue(session.getInitiator().isAccepted());
        assertFalse(session.getTarget().isAccepted());
    }

    @Test
    void aTradeIsReadyToSettleOnceTheCountdownRunsOut() {
        final TradeSession session = new TradeSession(alice, bob, 60_000, 0);
        session.accept(alice);
        session.accept(bob);

        assertTrue(session.isReadyToSettle());
    }

    @Test
    void acceptingOutsideNegotiationDoesNothing() {
        final TradeSession session = new TradeSession(alice, bob, 60_000, 5_000);
        session.setState(TradeState.CANCELLED);

        session.accept(alice);

        assertFalse(session.getInitiator().isAccepted());
        assertFalse(session.isActive());
    }

    @Test
    void eachPlayerSeesTheirOwnOfferAndTheOthers() {
        final TradeSession session = new TradeSession(alice, bob, 60_000, 5_000);

        assertSame(session.getInitiator(), session.offerOf(alice));
        assertSame(session.getTarget(), session.opponentOf(alice));
        assertSame(session.getInitiator(), session.opponentOf(bob));
        assertTrue(session.involves(bob));
        assertFalse(session.involves(UUID.randomUUID()));
    }

    @Test
    void everyChangeRedrawsTheWindowsWatchingIt() {
        final TradeSession session = new TradeSession(alice, bob, 60_000, 5_000);
        final AtomicInteger redraws = new AtomicInteger();
        session.observe(redraws::incrementAndGet);

        session.accept(alice);
        session.markChanged();

        assertEquals(2, redraws.get());
    }

    @Test
    void anAmountOfNothingTakesACurrencyOffTheTable() {
        final TradeOffer offer = new TradeOffer(alice);
        offer.setCurrency(coins, 50);
        assertEquals(50, offer.getCurrency(coins));
        assertFalse(offer.isEmpty());

        offer.setCurrency(coins, 0);

        assertEquals(0, offer.getCurrency(coins));
        assertTrue(offer.isEmpty());
    }
}
