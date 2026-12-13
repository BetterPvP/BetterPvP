package me.mykindos.betterpvp.core.framework.economy.ledger;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import me.mykindos.betterpvp.ledger.LedgerProtocol;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.ledger.LedgerTransport;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.function.Function;

/**
 * The ledger as the ledger service keeps it. Every posting is a request to the service, and each held account's
 * cached balance, such as a player's {@code BALANCE} property, is set to the balance the service answers with.
 * <p>
 * Answers arrive in any order, so each account remembers the sequence of the answer it last took and ignores older
 * ones.
 * <p>
 * A posting changes balances other servers may hold too, such as auction proceeds for a player on another server, or
 * a clan's coins. So the server that posted announces each held account's new balance, and every server applies it to
 * the account it holds, by the same sequence rule. Which accounts a server holds is answered by the holders it was
 * given and those added with {@link #hold}.
 * <p>
 * A cached balance is only set once this server has opened its account, and a posting opens each held account it
 * moves before it is sent. Before the first open, the cached balance is what the account opens with, and the service
 * adds it to anything already posted there. Setting it to a posting's answer first would lose the old balance and
 * count that posting twice.
 * <p>
 * A referenced posting whose answer is lost is sent again until the ledger answers, through {@link PostingRetry}. One
 * that could not be sent at all, because the ledger cannot be reached, is refused at once.
 */
public class ServiceLedger implements Ledger {

    private final LedgerTransport transport;
    private final Executor mainThread;
    private final Function<Duration, Executor> delays;
    private final Cache<String, Long> sequences = Caffeine.newBuilder().expireAfterAccess(Duration.ofHours(6)).build();
    private final Cache<String, Boolean> opened = Caffeine.newBuilder().maximumSize(100_000).build();
    private final @Nullable MessageBus bus;
    private final List<Function<String, @Nullable LedgerBalance>> holders = new CopyOnWriteArrayList<>();

    /** A ledger that neither announces balances nor follows other servers' announcements. */
    public ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread) {
        this(transport, mainThread, PostingRetry.realDelays(), null, account -> null);
    }

    /**
     * @param bus      carries each held account's new balance to the other servers
     * @param heldHere this server's cached balance of an account, or null when this server does not hold it
     */
    public ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread, @NotNull MessageBus bus,
                         @NotNull Function<String, @Nullable LedgerBalance> heldHere) {
        this(transport, mainThread, PostingRetry.realDelays(), bus, heldHere);
    }

    /** @param retryDelay runs every retry after a lost answer, whatever the wait would be */
    ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread, @NotNull Executor retryDelay) {
        this(transport, mainThread, wait -> retryDelay, null, account -> null);
    }

    ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread, @NotNull Executor retryDelay,
                  @NotNull MessageBus bus, @NotNull Function<String, @Nullable LedgerBalance> heldHere) {
        this(transport, mainThread, wait -> retryDelay, bus, heldHere);
    }

    private ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread,
                          @NotNull Function<Duration, Executor> delays, @Nullable MessageBus bus,
                          @NotNull Function<String, @Nullable LedgerBalance> heldHere) {
        this.transport = transport;
        this.mainThread = mainThread;
        this.delays = delays;
        this.bus = bus;
        this.holders.add(heldHere);
        if (bus != null) {
            bus.subscribe(LedgerProtocol.BALANCE, message -> heard(message.getPayload()));
        }
    }

    @Override
    public void hold(@NotNull Function<String, @Nullable LedgerBalance> holder) {
        holders.add(holder);
    }

    @Override
    public @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements,
                                                          @Nullable String reference) {
        return post(movements, reference, null);
    }

    @Override
    public @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements, @Nullable String reference,
                                                          @Nullable Runnable stillWaiting) {
        final LedgerPosting posting = Movement.posting(movements, reference);
        if (posting.problem() != null) {
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.INVALID));
        }
        final Map<String, LedgerBalance> held = new HashMap<>();
        for (Movement movement : movements) {
            track(movement.getFrom(), held);
            track(movement.getTo(), held);
        }

        final Map<String, String> payload = LedgerProtocol.encode(posting);
        final CompletableFuture<LedgerReceipt> answer;
        if (reference == null) {
            answer = send(held, payload);
        } else if (!transport.isAvailable()) {
            // Nothing was sent, so nothing can have landed
            answer = CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));
        } else {
            // A referenced posting lands at most once, and asking again answers whether it did
            answer = PostingRetry.untilAnswered(() -> send(held, payload),
                    stillWaiting == null ? null : () -> mainThread.execute(stillWaiting), delays);
        }
        return answer.thenApplyAsync(receipt -> cache(receipt, held), mainThread);
    }

    /** Opens each held account this server has not opened yet, then sends the posting if every one opened. */
    private @NotNull CompletableFuture<LedgerReceipt> send(@NotNull Map<String, LedgerBalance> held,
                                                           @NotNull Map<String, String> payload) {
        final List<CompletableFuture<LedgerReceipt>> openings = new ArrayList<>();
        held.forEach((account, balance) -> {
            if (opened.getIfPresent(account) == null) {
                openings.add(open(LedgerParty.held(account, balance)));
            }
        });
        return CompletableFuture.allOf(openings.toArray(CompletableFuture[]::new)).thenCompose(ignored -> {
            for (CompletableFuture<LedgerReceipt> opening : openings) {
                final LedgerReceipt receipt = opening.join();
                if (!receipt.isPosted()) {
                    return CompletableFuture.completedFuture(LedgerReceipt.of(receipt.getStatus()));
                }
            }
            return transport.ask(LedgerProtocol.POST, payload);
        });
    }

    @Override
    public @NotNull CompletableFuture<LedgerReceipt> open(@NotNull LedgerParty party) {
        final LedgerBalance balance = party.getBalance();
        if (balance == null) {
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.INVALID));
        }
        return transport.ask(LedgerProtocol.OPEN, LedgerProtocol.encodeOpen(party.getAccount(), balance.get()))
                .thenApplyAsync(receipt -> {
                    if (receipt.isPosted()) {
                        opened.put(party.getAccount(), true);
                    }
                    return cache(receipt, Map.of(party.getAccount(), balance));
                }, mainThread);
    }

    /** The announcement of a held account's balance after the posting with {@code sequence}. */
    static @NotNull BusMessage balanceMessage(@NotNull String account, long balance, long sequence) {
        return BusMessage.of(LedgerProtocol.BALANCE, LedgerProtocol.encodeBalance(account, balance, sequence));
    }

    @Override
    public boolean isAvailable() {
        return transport.isAvailable();
    }

    private static void track(@NotNull LedgerParty party, @NotNull Map<String, LedgerBalance> held) {
        if (party.getBalance() != null) {
            held.put(party.getAccount(), party.getBalance());
        }
    }

    private @NotNull LedgerReceipt cache(@NotNull LedgerReceipt receipt, @NotNull Map<String, LedgerBalance> held) {
        if (!receipt.isPosted()) {
            return receipt;
        }
        receipt.getBalances().forEach((account, balance) -> {
            final LedgerBalance holder = held.get(account);
            if (holder != null) {
                take(account, balance, receipt.getSequence(), holder);
            }
            if (bus != null && LedgerAccounts.isHeld(account)) {
                bus.publish(balanceMessage(account, balance, receipt.getSequence()));
            }
        });
        return receipt;
    }

    /**
     * Applies another server's announcement to the account this server holds, if it holds it. Runs on the bus thread,
     * so an account held elsewhere costs no main-thread task.
     */
    private void heard(@NotNull Map<String, String> payload) {
        final String account;
        final long balance;
        final long sequence;
        try {
            account = LedgerProtocol.balanceAccount(payload);
            balance = LedgerProtocol.balanceAmount(payload);
            sequence = LedgerProtocol.balanceSequence(payload);
        } catch (IllegalArgumentException ex) {
            return;
        }
        final LedgerBalance holder = heldHere(account);
        if (holder != null) {
            // A cached balance is only touched on the main thread
            mainThread.execute(() -> take(account, balance, sequence, holder));
        }
    }

    private @Nullable LedgerBalance heldHere(@NotNull String account) {
        for (Function<String, @Nullable LedgerBalance> holder : holders) {
            final LedgerBalance balance = holder.apply(account);
            if (balance != null) {
                return balance;
            }
        }
        return null;
    }

    /** Sets a cached balance unless the account is not open here yet, or a newer one has been taken already. */
    private void take(@NotNull String account, long balance, long sequence, @NotNull LedgerBalance holder) {
        if (opened.getIfPresent(account) == null) {
            return;
        }
        final Long seen = sequences.getIfPresent(account);
        if (seen != null && seen > sequence) {
            return;
        }
        sequences.put(account, sequence);
        holder.set(balance);
    }
}
