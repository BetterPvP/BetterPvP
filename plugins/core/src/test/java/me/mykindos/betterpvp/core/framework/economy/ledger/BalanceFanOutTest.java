package me.mykindos.betterpvp.core.framework.economy.ledger;

import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.LocalMessageBus;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerProtocol;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every server's cached player and clan balances follow postings made on any server (CLANS-181). */
@DisplayName("A held balance on every server")
class BalanceFanOutTest {

    private final LostAnswerTransport service = new LostAnswerTransport();
    private final LocalMessageBus bus = new LocalMessageBus(() -> "network");
    private final String steve = LedgerAccounts.player(UUID.randomUUID());

    @Test
    @DisplayName("a credit posted on one server shows on the server that holds the player")
    void aCreditElsewhereShowsHere() throws Exception {
        final Map<String, LedgerBalance> heldOnCamp = new HashMap<>();
        final ServiceLedger spawn = ledger(new HashMap<>());
        final ServiceLedger camp = ledger(heldOnCamp);
        final Cached onCamp = new Cached(100);
        heldOnCamp.put(steve, onCamp);
        camp.open(LedgerParty.held(steve, onCamp)).join();

        spawn.move(LedgerParty.system(LedgerAccounts.SHOP), LedgerParty.held(steve, new Cached(0)), 50,
                "shop.sell").join();

        awaitBalance(onCamp, 150);
    }

    @Test
    @DisplayName("a credit elsewhere leaves a player this server has not opened yet alone")
    void aCreditElsewhereWaitsForTheOpenHere() throws Exception {
        final Map<String, LedgerBalance> heldOnCamp = new HashMap<>();
        final ServiceLedger spawn = ledger(new HashMap<>());
        ledger(heldOnCamp);
        final Cached onCamp = new Cached(80_000);
        heldOnCamp.put(steve, onCamp);

        spawn.move(LedgerParty.system(LedgerAccounts.SHOP), LedgerParty.held(steve, new Cached(0)), 50,
                "shop.sell").join();
        Thread.sleep(200);

        assertEquals(80_000, onCamp.get(), "the old balance is what the account still has to open with");
    }

    @Test
    @DisplayName("an older balance heard after a newer one leaves the newer balance")
    void anOlderBalanceIsIgnored() throws Exception {
        final Map<String, LedgerBalance> heldOnCamp = new HashMap<>();
        final ServiceLedger spawn = ledger(new HashMap<>());
        final ServiceLedger camp = ledger(heldOnCamp);
        final Cached onCamp = new Cached(0);
        heldOnCamp.put(steve, onCamp);
        camp.open(LedgerParty.held(steve, onCamp)).join();

        spawn.move(LedgerParty.system(LedgerAccounts.SHOP), LedgerParty.held(steve, new Cached(0)), 30, "a").join();
        spawn.move(LedgerParty.system(LedgerAccounts.SHOP), LedgerParty.held(steve, new Cached(0)), 20, "b").join();
        awaitBalance(onCamp, 50);

        // The first posting's announcement arrives again, late
        bus.publish(ServiceLedger.balanceMessage(steve, 30, 1));
        Thread.sleep(200);

        assertEquals(50, onCamp.get());
    }

    @Test
    @DisplayName("a clan's balance posted on one server shows on a server that holds the clan")
    void aClanBalanceElsewhereShowsHere() throws Exception {
        final String clan = LedgerAccounts.clan(7);
        final ServiceLedger spawn = ledger(new HashMap<>());
        final ServiceLedger camp = ledger(new HashMap<>());
        final Cached onCamp = new Cached(200);
        camp.hold(account -> clan.equals(account) ? onCamp : null);
        camp.open(LedgerParty.held(clan, onCamp)).join();

        spawn.move(LedgerParty.system(LedgerAccounts.AUCTION_HOUSE), LedgerParty.held(clan, new Cached(200)), 25,
                "auction.proceeds").join();

        awaitBalance(onCamp, 225);
    }

    @Test
    @DisplayName("an announcement is applied on the main thread, and one for an account held elsewhere costs it nothing")
    void announcementsAreCheckedBeforeTheMainThread() throws Exception {
        final List<Runnable> mainThread = new CopyOnWriteArrayList<>();
        final Cached cached = new Cached(70);
        final ServiceLedger camp = new ServiceLedger(service, mainThread::add, Runnable::run, bus,
                account -> steve.equals(account) ? cached : null);
        camp.open(LedgerParty.held(steve, cached));
        mainThread.forEach(Runnable::run);
        // The open announces the balance it answered with too
        delivered();
        mainThread.clear();

        bus.publish(ServiceLedger.balanceMessage(LedgerAccounts.player(UUID.randomUUID()), 5, 50));
        bus.publish(ServiceLedger.balanceMessage(steve, 90, 51));
        delivered();

        assertEquals(1, mainThread.size(), "only the account held here is handed to the main thread");
        assertEquals(70, cached.get());
        mainThread.forEach(Runnable::run);
        assertEquals(90, cached.get());
    }

    @Test
    @DisplayName("an announcement that cannot be read changes nothing")
    void anUnreadableAnnouncementIsIgnored() throws Exception {
        final Map<String, LedgerBalance> held = new HashMap<>();
        ledger(held);
        final Cached cached = new Cached(70);
        held.put(steve, cached);

        bus.publish(BusMessage.of(LedgerProtocol.BALANCE, Map.of("account", steve, "balance", "lots")));
        Thread.sleep(200);

        assertEquals(70, cached.get());
    }

    /** Waits until the bus has delivered everything published so far, since it delivers in order on one thread. */
    private void delivered() throws InterruptedException {
        final CountDownLatch reached = new CountDownLatch(1);
        bus.subscribe("test.delivered", message -> reached.countDown());
        bus.publish(BusMessage.of("test.delivered", Map.of()));
        assertTrue(reached.await(2, TimeUnit.SECONDS));
    }

    private ServiceLedger ledger(Map<String, LedgerBalance> held) {
        return new ServiceLedger(service, Runnable::run, Runnable::run, bus, held::get);
    }

    private static void awaitBalance(Cached cached, long expected) throws InterruptedException {
        final long deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
        while (cached.get() != expected && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertEquals(expected, cached.get(), "the cached balance never followed the ledger");
    }

    /** One server's cached copy of a balance. */
    private static final class Cached implements LedgerBalance {

        private final AtomicLong value;

        Cached(long value) {
            this.value = new AtomicLong(value);
        }

        @Override
        public long get() {
            return value.get();
        }

        @Override
        public void set(long balance) {
            value.set(balance);
        }
    }
}
