package me.mykindos.betterpvp.core.framework.economy.ledger;

import me.mykindos.betterpvp.ledger.LedgerAccounts;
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
    }

    @Test
    void aPostingBeforeTheFirstOpenLeavesTheBalanceTheAccountOpensWith() {
        final ServiceLedger unopened = new ServiceLedger(service, Runnable::run, Runnable::run);
        final Balance bob = new Balance(80_000);
        final LedgerParty bobParty = LedgerParty.held(BOB, bob);
        service.answers.add(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));
        assertFalse(unopened.open(bobParty).join().isPosted());

        // A coin drop reaches the account before it is open: the service creates it with 50
        service.answers.add(posted(11, Map.of(BOB, 50L)));
        assertTrue(unopened.move(LedgerParty.system(LedgerAccounts.SHOP), bobParty, 50, "coins").join().isPosted());
        assertEquals(80_000, bob.value, "the old balance is what the account still has to open with");

        service.answers.add(posted(12, Map.of(BOB, 80_050L)));
        assertTrue(unopened.open(bobParty).join().isPosted());
        assertEquals("80000", service.lastPayload.get("opening"));
        assertEquals(80_050, bob.value);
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
    void aReferencedPostingGivesUpAfterFourLostAnswers() {
        for (int i = 0; i < 6; i++) {
            service.answers.add(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));
        }

        assertEquals(LedgerStatus.UNAVAILABLE, move(10).getStatus());
        assertEquals(4, service.asked);
        assertEquals(100, alice.value);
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

        assertEquals(LedgerProtocol.OPEN, service.lastTopic);
        assertEquals("100", service.lastPayload.get("opening"));
        assertEquals(250, alice.value);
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
        int asked;
        boolean available = true;
        String lastTopic;
        Map<String, String> lastPayload;

        @Override
        public @NotNull CompletableFuture<LedgerReceipt> ask(@NotNull String topic, @NotNull Map<String, String> payload) {
            asked++;
            lastTopic = topic;
            lastPayload = payload;
            return CompletableFuture.completedFuture(answers.isEmpty() ? LedgerReceipt.of(LedgerStatus.UNAVAILABLE) : answers.poll());
        }

        @Override
        public boolean isAvailable() {
            return available;
        }
    }

}
