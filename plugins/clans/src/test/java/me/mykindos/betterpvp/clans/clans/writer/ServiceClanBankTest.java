package me.mykindos.betterpvp.clans.clans.writer;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.core.framework.economy.ledger.Movement;
import me.mykindos.betterpvp.core.framework.economy.ledger.ServiceLedger;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.LocalMessageBus;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerEntry;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import me.mykindos.betterpvp.ledger.LedgerProtocol;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.ledger.LedgerTransport;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A networked server's clan coins go through the one ledger path: the ledger opens a clan's account before its first
 * posting, and follows the clan balances other servers post to the clans this server has loaded.
 */
class ServiceClanBankTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanManager manager;
    private LocalMessageBus bus;
    private FakeService service;
    private ServiceClanBank bank;
    private Clan clan;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        manager = harness.getComponent().clanManager();
        bus = new LocalMessageBus(() -> "test");
        service = new FakeService();
        final ServiceLedger ledger = new ServiceLedger(service, this::oneAtATime, bus, account -> null);
        bank = WriterFixtures.serviceClanBank(harness.getPlugin(), ledger, manager);
        clan = new Clan(7);
        clan.setName("Wolves");
        manager.addObject(clan.getId(), clan);
    }

    @AfterEach
    void tearDown() {
        bus.close();
        harness.close();
    }

    @Test
    void aClanAccountIsOpenedOnceBeforeItsFirstPosting() {
        clan.setBalance(100);

        assertTrue(bank.post(List.of(fromClan(10)), "upkeep:1").join().isPosted());
        assertTrue(bank.post(List.of(fromClan(10)), "upkeep:2").join().isPosted());

        assertEquals(1, service.opens);
        assertEquals(80, service.balances.get(LedgerAccounts.clan(7)));
        assertEquals(80, clan.getBalance());
    }

    @Test
    void coinsPostedToAClanBeforeItsAccountOpensHereAddToItsBalance() {
        clan.setBalance(100);
        // Another server pays the clan before this one has opened its account
        service.balances.put(LedgerAccounts.clan(7), 25L);
        bus.publish(announcement(7, 25, 4));
        delivered();
        assertEquals(100, clan.getBalance(), "an account not opened here keeps its own balance");

        bank.sync(List.of(clan));

        harness.await(() -> clan.getBalance() == 125);
        assertEquals(125, service.balances.get(LedgerAccounts.clan(7)));
    }

    @Test
    void aBalanceAnotherServerPostsReachesALoadedClanByLedgerSequence() {
        bank.sync(List.of(clan));

        bus.publish(announcement(7, 70, 10));
        harness.await(() -> clan.getBalance() == 70);

        bus.publish(announcement(7, 5, 9));
        bus.publish(announcement(7, 90, 11));
        harness.await(() -> clan.getBalance() == 90);
    }

    @Test
    void onlyClansThisServerHasLoadedAreHeldHere() {
        assertEquals(LedgerAccounts.clan(7), LedgerParty.held(LedgerAccounts.clan(7),
                bank.heldHere(LedgerAccounts.clan(7))).getAccount());
        assertNull(bank.heldHere(LedgerAccounts.clan(99)));
        assertNull(bank.heldHere(LedgerAccounts.player(UUID.randomUUID())));
    }

    @Test
    void aLoadedClanWhoseAccountCouldNotBeOpenedIsTriedAgainLater() {
        service.open = LedgerStatus.UNAVAILABLE;

        bank.sync(List.of(clan));
        assertEquals(1, service.opens);

        service.open = LedgerStatus.POSTED;
        harness.getServer().getScheduler().performTicks(20L * 30);
        harness.await(() -> service.opens == 2);
    }

    /** Waits until the bus has delivered everything published so far, since it delivers in order on one thread. */
    private void delivered() {
        final AtomicBoolean reached = new AtomicBoolean();
        bus.subscribe("test.delivered", message -> reached.set(true));
        bus.publish(BusMessage.of("test.delivered", Map.of()));
        harness.await(reached::get);
    }

    /**
     * Stands in for the main thread. The bus delivers the ledger's own announcements on another thread, and a balance
     * is only safe when they and the answers to postings never run at the same time.
     */
    private synchronized void oneAtATime(Runnable task) {
        task.run();
    }

    private Movement fromClan(long amount) {
        return new Movement(bank.account(clan), LedgerParty.system("upkeep"), amount, "upkeep");
    }

    private static BusMessage announcement(long clan, long balance, long sequence) {
        return BusMessage.of(LedgerProtocol.BALANCE,
                LedgerProtocol.encodeBalance(LedgerAccounts.clan(clan), balance, sequence));
    }

    /** The ledger service: the first open of an account adds its opening balance to anything already posted there. */
    private static final class FakeService implements LedgerTransport {

        private final Map<String, Long> balances = new HashMap<>();
        private final Set<String> opened = new HashSet<>();
        private LedgerStatus open = LedgerStatus.POSTED;
        private volatile int opens;
        private long sequence;

        @Override
        public synchronized @NotNull CompletableFuture<LedgerReceipt> ask(@NotNull String topic,
                                                                         @NotNull Map<String, String> payload) {
            if (LedgerProtocol.OPEN.equals(topic)) {
                opens++;
                if (open != LedgerStatus.POSTED) {
                    return CompletableFuture.completedFuture(LedgerReceipt.of(open));
                }
                final String account = LedgerProtocol.openAccount(payload);
                if (opened.add(account)) {
                    balances.merge(account, LedgerProtocol.openingBalance(payload), Long::sum);
                }
                return CompletableFuture.completedFuture(
                        new LedgerReceipt(LedgerStatus.POSTED, Map.of(account, balances.get(account)), ++sequence));
            }
            final LedgerPosting posting = LedgerProtocol.decodePosting(payload);
            final Map<String, Long> moved = new HashMap<>();
            for (LedgerEntry entry : posting.getEntries()) {
                moved.put(entry.getFrom(), balances.merge(entry.getFrom(), -entry.getAmount(), Long::sum));
                moved.put(entry.getTo(), balances.merge(entry.getTo(), entry.getAmount(), Long::sum));
            }
            return CompletableFuture.completedFuture(new LedgerReceipt(LedgerStatus.POSTED, moved, ++sequence));
        }

        @Override
        public boolean isAvailable() {
            return true;
        }
    }
}
