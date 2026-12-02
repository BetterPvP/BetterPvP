package me.mykindos.betterpvp.clans.clans.writer;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.protocol.ClanBalance;
import me.mykindos.betterpvp.clans.protocol.ClanTopics;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.core.framework.economy.ledger.Movement;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.LocalMessageBus;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A networked server's clan coins: accounts opened once before a posting, postings refused while an account can't be
 * opened, and balances announced and followed across servers by ledger sequence.
 */
class ServiceClanBankTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanManager manager;
    private LocalMessageBus bus;
    private FakeLedger ledger;
    private ServiceClanBank bank;
    private Clan clan;
    private final List<ClanBalance> announced = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        manager = harness.getComponent().clanManager();
        bus = new LocalMessageBus(() -> "test");
        ledger = new FakeLedger();
        bank = new ServiceClanBank(harness.getPlugin(), ledger, bus, manager);
        bus.subscribe(ClanTopics.BALANCE, message -> announced.add(ClanBalance.fromPayload(message.getPayload())));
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
    void aClanAccountIsOpenedOnceThenPostedAndItsBalanceAnnounced() {
        ledger.answer = new LedgerReceipt(LedgerStatus.POSTED, Map.of(LedgerAccounts.clan(7), 40L), 5);

        final LedgerReceipt receipt = bank.post(List.of(fromClan(10)), "upkeep:1").join();
        bank.post(List.of(fromClan(10)), "upkeep:2").join();

        assertTrue(receipt.isPosted());
        assertEquals(1, ledger.opened.size(), "Opened on the first posting only");
        assertEquals(List.of("upkeep:1", "upkeep:2"), ledger.references);
        harness.await(() -> announced.size() == 2);
        assertEquals(new ClanBalance(7, 40, 5), announced.getFirst());
    }

    @Test
    void nothingIsPostedForAClanWhoseAccountCannotBeOpened() {
        ledger.openStatus = LedgerStatus.UNAVAILABLE;

        final LedgerReceipt receipt = bank.post(List.of(fromClan(10)), null).join();

        assertEquals(LedgerStatus.UNAVAILABLE, receipt.getStatus());
        assertTrue(ledger.references.isEmpty(), "A posting would open the account empty");
    }

    @Test
    void aPostingBetweenSystemAccountsOpensNothing() {
        ledger.answer = new LedgerReceipt(LedgerStatus.POSTED, Map.of(), 1);

        bank.post(List.of(new Movement(LedgerParty.system("mint"), LedgerParty.system("sink"), 5, "test")), null).join();

        assertTrue(ledger.opened.isEmpty());
        assertEquals(1, ledger.references.size());
    }

    @Test
    void aNewerBalanceFromAnotherServerIsKeptAndAnOlderOneIgnored() {
        arrive(new ClanBalance(7, 70, 10));
        harness.await(() -> clan.getBalance() == 70);

        arrive(new ClanBalance(7, 5, 9));
        arrive(BusMessage.of(ClanTopics.BALANCE, "clan", "not a number"));
        arrive(new ClanBalance(7, 90, 11));
        harness.await(() -> clan.getBalance() == 90);
    }

    @Test
    void aBalanceOlderThanThisServersOwnPostingIsIgnored() {
        ledger.answer = new LedgerReceipt(LedgerStatus.POSTED, Map.of(LedgerAccounts.clan(7), 40L), 20);
        bank.post(List.of(fromClan(10)), null).join();
        clan.setBalance(40);

        arrive(new ClanBalance(7, 1, 19));
        arrive(new ClanBalance(7, 41, 21));

        harness.await(() -> clan.getBalance() == 41);
    }

    @Test
    void loadedClansHaveTheirAccountsOpenedAndAFailedOneIsTriedAgainLater() {
        ledger.openStatus = LedgerStatus.UNAVAILABLE;

        bank.sync(List.of(clan));
        assertEquals(1, ledger.opened.size());

        ledger.openStatus = LedgerStatus.POSTED;
        harness.getServer().getScheduler().performTicks(20L * 30);
        harness.await(() -> ledger.opened.size() == 2);

        bank.sync(List.of(clan));
        assertEquals(2, ledger.opened.size(), "An opened account isn't opened again");
        assertFalse(ledger.opened.stream().anyMatch(party -> !party.getAccount().equals(LedgerAccounts.clan(7))));
    }

    private Movement fromClan(long amount) {
        return new Movement(bank.account(clan), LedgerParty.system("upkeep"), amount, "upkeep");
    }

    private void arrive(ClanBalance balance) {
        arrive(BusMessage.of(ClanTopics.BALANCE, balance.toPayload()));
    }

    private void arrive(BusMessage message) {
        bus.publish(message);
    }

    /** Answers as the ledger service would, and remembers what it was asked. */
    private static final class FakeLedger implements Ledger {

        private LedgerStatus openStatus = LedgerStatus.POSTED;
        private LedgerReceipt answer = LedgerReceipt.of(LedgerStatus.POSTED);
        private final List<LedgerParty> opened = new CopyOnWriteArrayList<>();
        private final List<String> references = new CopyOnWriteArrayList<>();

        @Override
        public @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements,
                                                              @Nullable String reference) {
            references.add(reference == null ? "" : reference);
            return CompletableFuture.completedFuture(answer);
        }

        @Override
        public @NotNull CompletableFuture<LedgerReceipt> open(@NotNull LedgerParty party) {
            opened.add(party);
            return CompletableFuture.completedFuture(new LedgerReceipt(openStatus, Map.of(), 3));
        }

        @Override
        public boolean isAvailable() {
            return true;
        }

    }

}
