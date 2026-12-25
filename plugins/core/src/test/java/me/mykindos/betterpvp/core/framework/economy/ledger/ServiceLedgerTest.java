package me.mykindos.betterpvp.core.framework.economy.ledger;

import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerEntry;
import me.mykindos.betterpvp.ledger.LedgerProtocol;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.ledger.LedgerTransport;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A server's cached balances follow the ledger service's answers, newest first, and a retry never moves coins twice. */
class ServiceLedgerTest {

    private static final String ALICE = LedgerAccounts.player(UUID.fromString("00000000-0000-0000-0000-000000000001"));

    private final ScriptedTransport service = new ScriptedTransport();
    private final List<Runnable> mainThread = new ArrayList<>();
    private final ServiceLedger ledger = new ServiceLedger(service, Runnable::run, Runnable::run);
    private final Balance alice = new Balance(100);
    private static final String BOB = LedgerAccounts.player(UUID.fromString("00000000-0000-0000-0000-000000000002"));

    @BeforeEach
    void openAlice() {
        service.answers.add(posted(0, Map.of(ALICE, 100L)));
        ledger.open(party()).join();
        service.asked = 0;
        service.topics.clear();
        service.payloads.clear();
    }

    @Test
    void aPostingOpensEachHeldAccountOnceBeforeItIsSent() {
        final ServiceLedger unopened = new ServiceLedger(service, Runnable::run, Runnable::run);
        final Balance bob = new Balance(80_000);
        final LedgerParty bobParty = LedgerParty.held(BOB, bob);
        // Another server paid Bob 50 before this one opened his account, so the open adds his old balance to it
        service.answers.add(posted(11, Map.of(BOB, 80_050L)));
        service.answers.add(posted(12, Map.of(BOB, 80_100L)));

        assertTrue(unopened.move(LedgerParty.system(LedgerAccounts.SHOP), bobParty, 50, "coins").join().isPosted());

        assertEquals(List.of(LedgerProtocol.OPEN, LedgerProtocol.POST), service.topics);
        assertEquals("80000", service.payloads.getFirst().get("opening"));
        assertEquals(80_100, bob.value);

        service.answers.add(posted(13, Map.of(BOB, 80_150L)));
        assertTrue(unopened.move(LedgerParty.system(LedgerAccounts.SHOP), bobParty, 50, "coins").join().isPosted());
        assertEquals(List.of(LedgerProtocol.OPEN, LedgerProtocol.POST, LedgerProtocol.POST), service.topics,
                "an opened account is not opened again");
    }

    @Test
    void aPostingWhoseAccountCannotBeOpenedIsNotSent() {
        final ServiceLedger unopened = new ServiceLedger(service, Runnable::run, Runnable::run);
        final Balance bob = new Balance(80_000);
        service.answers.add(LedgerReceipt.of(LedgerStatus.INVALID));

        final LedgerReceipt receipt = unopened.post(List.of(new Movement(LedgerParty.system(LedgerAccounts.SHOP),
                LedgerParty.held(BOB, bob), 50, "coins")), null).join();

        assertEquals(LedgerStatus.INVALID, receipt.getStatus());
        assertEquals(List.of(LedgerProtocol.OPEN), service.topics, "a posting would open the account empty");
        assertEquals(80_000, bob.value);
    }

    @Test
    void aPostedAnswerSetsEveryHeldBalanceItNames() {
        service.answers.add(posted(7, Map.of(ALICE, 60L, LedgerAccounts.SHOP, 40L)));

        assertTrue(move(40).isPosted());

        assertEquals(60, alice.value);
    }

    @Test
    void anAnswerThatDidNotPostLeavesBalancesAlone() {
        service.answers.add(LedgerReceipt.of(LedgerStatus.INSUFFICIENT_FUNDS));

        assertEquals(LedgerStatus.INSUFFICIENT_FUNDS, move(400).getStatus());

        assertEquals(100, alice.value);
    }

    @Test
    void anOlderAnswerArrivingLateNeverMovesABalanceBack() {
        service.answers.add(posted(9, Map.of(ALICE, 20L)));
        service.answers.add(posted(8, Map.of(ALICE, 60L)));

        move(80);
        move(40);

        assertEquals(20, alice.value, "the answer with sequence 9 is the newer one");
    }

    @Test
    void anAnswerWithTheSameSequenceIsTaken() {
        service.answers.add(posted(5, Map.of(ALICE, 70L)));
        service.answers.add(posted(5, Map.of(ALICE, 70L)));

        move(30);
        alice.value = 0;
        move(30);

        assertEquals(70, alice.value);
    }

    @Test
    void aMalformedPostingIsRefusedWithoutAskingTheService() {
        final LedgerReceipt receipt = ledger.post(List.of(new Movement(party(), party(), 10, "self")), null).join();

        assertEquals(LedgerStatus.INVALID, receipt.getStatus());
        assertEquals(0, service.asked);
    }

    @Test
    void aPostingWithoutAReferenceIsAskedOnceEvenWhenTheAnswerIsLost() {
        service.answers.add(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));

        final LedgerReceipt receipt = ledger.post(List.of(new Movement(party(), LedgerParty.system(LedgerAccounts.SHOP),
                10, "shop.buy")), null).join();

        assertEquals(LedgerStatus.UNAVAILABLE, receipt.getStatus());
        assertEquals(1, service.asked, "without a reference, asking again could move the coins twice");
    }

    @Test
    void aReferencedPostingIsAskedAgainWhileItsAnswerIsLost() {
        service.answers.add(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));
        service.answers.add(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));
        service.answers.add(posted(3, Map.of(ALICE, 90L)));

        assertTrue(move(10).isPosted());
        assertEquals(3, service.asked);
        assertEquals(90, alice.value);
    }

    @Test
    void aReferencedPostingIsAskedUntilTheLedgerAnswersAndSaysOnceThatItIsWaiting() {
        for (int i = 0; i < 6; i++) {
            service.answers.add(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));
        }
        service.answers.add(posted(3, Map.of(ALICE, 90L)));
        final AtomicInteger told = new AtomicInteger();

        final LedgerReceipt receipt = ledger.post(List.of(new Movement(party(), LedgerParty.system(LedgerAccounts.SHOP),
                10, "shop.buy")), "sale:1", told::incrementAndGet).join();

        assertTrue(receipt.isPosted());
        assertEquals(7, service.asked);
        assertEquals(1, told.get());
        assertEquals(90, alice.value);
    }

    @Test
    void aReferencedPostingIsRefusedAtOnceWhenTheLedgerCannotBeReached() {
        service.available = false;

        assertEquals(LedgerStatus.UNAVAILABLE, move(10).getStatus());
        assertEquals(0, service.asked, "nothing was sent, so nothing can have landed");
    }

    @Test
    void anAnswerOtherThanUnavailableIsNotAskedAgain() {
        service.answers.add(LedgerReceipt.of(LedgerStatus.DUPLICATE));

        assertEquals(LedgerStatus.DUPLICATE, move(10).getStatus());
        assertEquals(1, service.asked);
    }

    @Test
    void answersArriveOnTheMainThread() {
        final ServiceLedger onMain = new ServiceLedger(service, mainThread::add, Runnable::run);
        service.answers.add(posted(0, Map.of(ALICE, 100L)));
        onMain.open(party());
        mainThread.forEach(Runnable::run);
        mainThread.clear();
        service.answers.add(posted(1, Map.of(ALICE, 50L)));

        final CompletableFuture<LedgerReceipt> answer = onMain.move(party(), LedgerParty.system(LedgerAccounts.SHOP), 50, "x");

        assertFalse(answer.isDone());
        assertEquals(100, alice.value);
        mainThread.forEach(Runnable::run);
        assertTrue(answer.join().isPosted());
        assertEquals(50, alice.value);
    }

    @Test
    void openingAnAccountSendsItsBalanceAndTakesTheAnswer() {
        service.answers.add(posted(4, Map.of(ALICE, 250L)));

        assertTrue(ledger.open(party()).join().isPosted());

        assertEquals(List.of(LedgerProtocol.OPEN), service.topics);
        assertEquals("100", service.payloads.getLast().get("opening"));
        assertEquals(250, alice.value);
    }

    @Test
    void aMovementThatPaidForItemsSendsThemToTheService() {
        service.answers.add(posted(5, Map.of(ALICE, 70L)));

        ledger.move(new Movement(party(), LedgerParty.system(LedgerAccounts.SHOP), 30, "shop.buy",
                "minecraft:cobblestone", 3)).join();

        assertEquals(new LedgerEntry(ALICE, LedgerAccounts.SHOP, 30, "shop.buy",
                "minecraft:cobblestone", 3), LedgerProtocol.decodePosting(service.payloads.getLast()).getEntries().getFirst());
    }

    @Test
    void openingASystemAccountIsRefused() {
        assertEquals(LedgerStatus.INVALID, ledger.open(LedgerParty.system(LedgerAccounts.SHOP)).join().getStatus());
        assertEquals(0, service.asked);
    }

    @Test
    void theLedgerIsAvailableWhenTheServiceIs() {
        assertTrue(ledger.isAvailable());
        service.available = false;
        assertFalse(ledger.isAvailable());
    }

    private LedgerReceipt move(long amount) {
        return ledger.move(party(), LedgerParty.system(LedgerAccounts.SHOP), amount, "shop.buy").join();
    }

    private LedgerParty party() {
        return LedgerParty.held(ALICE, alice);
    }

    private static LedgerReceipt posted(long sequence, Map<String, Long> balances) {
        return new LedgerReceipt(LedgerStatus.POSTED, balances, sequence);
    }

    private static final class Balance implements LedgerBalance {
        long value;

        Balance(long value) {
            this.value = value;
        }

        @Override
        public long get() {
            return value;
        }

        @Override
        public void set(long balance) {
            value = balance;
        }
    }

    /** Answers each ask with the next scripted receipt. */
    private static final class ScriptedTransport implements LedgerTransport {
        final Deque<LedgerReceipt> answers = new ArrayDeque<>();
        final List<String> topics = new ArrayList<>();
        final List<Map<String, String>> payloads = new ArrayList<>();
        int asked;
        boolean available = true;

        @Override
        public @NotNull CompletableFuture<LedgerReceipt> ask(@NotNull String topic, @NotNull Map<String, String> payload) {
            asked++;
            topics.add(topic);
            payloads.add(payload);
            return CompletableFuture.completedFuture(answers.isEmpty() ? LedgerReceipt.of(LedgerStatus.UNAVAILABLE) : answers.poll());
        }

        @Override
        public boolean isAvailable() {
            return available;
        }
    }

}
