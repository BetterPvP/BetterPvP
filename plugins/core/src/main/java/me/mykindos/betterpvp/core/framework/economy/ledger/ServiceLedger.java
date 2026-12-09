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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * The ledger as the ledger service keeps it. Every posting is a request to the service, and each held account's
 * cached balance, such as a player's {@code BALANCE} property, is set to the balance the service answers with.
 * <p>
 * Answers arrive in any order, so each account remembers the sequence of the answer it last took and ignores older
 * ones.
 * <p>
 * A posting changes balances other servers may hold too, such as auction proceeds for a player on another server. So
 * the server that posted announces each player account's new balance, and every server applies it to the player it
 * holds, by the same sequence rule.
 * <p>
 * A cached balance is only set once this server has opened its account. Before the first open, the cached balance is
 * what the account opens with, and the service adds it to anything already posted there. Setting it to a posting's
 * answer first would lose the old balance and count that posting twice.
 */
public class ServiceLedger implements Ledger {

    private final LedgerTransport transport;
    private final Executor mainThread;
    private final Executor retryDelay;
    private final Cache<String, Long> sequences = Caffeine.newBuilder().expireAfterAccess(Duration.ofHours(6)).build();
    private final Cache<String, Boolean> opened = Caffeine.newBuilder().maximumSize(100_000).build();
    private final @Nullable MessageBus bus;
    private final Function<String, @Nullable LedgerBalance> heldHere;

    /** A ledger that neither announces balances nor follows other servers' announcements. */
    public ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread) {
        this(transport, mainThread, CompletableFuture.delayedExecutor(500, TimeUnit.MILLISECONDS));
    }

    /**
     * @param bus      carries each player account's new balance to the other servers
     * @param heldHere this server's cached balance of an account, or null when this server does not hold it
     */
    public ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread, @NotNull MessageBus bus,
                         @NotNull Function<String, @Nullable LedgerBalance> heldHere) {
        this(transport, mainThread, CompletableFuture.delayedExecutor(500, TimeUnit.MILLISECONDS), bus, heldHere);
    }

    /** @param retryDelay runs each retry after a lost answer, once the ledger has had a moment */
    ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread, @NotNull Executor retryDelay) {
        this.transport = transport;
        this.mainThread = mainThread;
        this.retryDelay = retryDelay;
        this.bus = null;
        this.heldHere = account -> null;
    }

    ServiceLedger(@NotNull LedgerTransport transport, @NotNull Executor mainThread, @NotNull Executor retryDelay,
                  @NotNull MessageBus bus, @NotNull Function<String, @Nullable LedgerBalance> heldHere) {
        this.transport = transport;
        this.mainThread = mainThread;
        this.retryDelay = retryDelay;
        this.bus = bus;
        this.heldHere = heldHere;
        // Bus handlers run off the main thread, and a cached balance is only touched on it
        bus.subscribe(LedgerProtocol.BALANCE, message -> mainThread.execute(() -> heard(message.getPayload())));
    }

    @Override
    public @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements,
                                                          @Nullable String reference) {
        final LedgerPosting posting = Movement.posting(movements, reference);
        if (posting.problem() != null) {
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.INVALID));
        }
        final Map<String, LedgerBalance> holders = new HashMap<>();
        for (Movement movement : movements) {
            track(movement.getFrom(), holders);
            track(movement.getTo(), holders);
        }

        final Map<String, String> payload = LedgerProtocol.encode(posting);
        final CompletableFuture<LedgerReceipt> answer = reference == null
                ? transport.ask(LedgerProtocol.POST, payload)
                : askUntilAnswered(payload, 4);
        return answer.thenApplyAsync(receipt -> cache(receipt, holders), mainThread);
    }

    /**
     * Asks again while the answer is lost. A referenced posting lands at most once, and asking again answers whether it
     * did, so a retry cannot move coins twice.
     */
    private @NotNull CompletableFuture<LedgerReceipt> askUntilAnswered(@NotNull Map<String, String> payload, int attempts) {
        return transport.ask(LedgerProtocol.POST, payload).thenCompose(receipt -> {
            if (receipt.getStatus() != LedgerStatus.UNAVAILABLE || attempts <= 1) {
                return CompletableFuture.completedFuture(receipt);
            }
            return CompletableFuture.supplyAsync(() -> null, retryDelay)
                    .thenCompose(ignored -> askUntilAnswered(payload, attempts - 1));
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

    /** The announcement of a player account's balance after the posting with {@code sequence}. */
    static @NotNull BusMessage balanceMessage(@NotNull String account, long balance, long sequence) {
        return BusMessage.of(LedgerProtocol.BALANCE, LedgerProtocol.encodeBalance(account, balance, sequence));
    }

    @Override
    public boolean isAvailable() {
        return transport.isAvailable();
    }

    private static void track(@NotNull LedgerParty party, @NotNull Map<String, LedgerBalance> holders) {
        if (party.getBalance() != null) {
            holders.put(party.getAccount(), party.getBalance());
        }
    }

    private @NotNull LedgerReceipt cache(@NotNull LedgerReceipt receipt, @NotNull Map<String, LedgerBalance> holders) {
        if (!receipt.isPosted()) {
            return receipt;
        }
        receipt.getBalances().forEach((account, balance) -> {
            final LedgerBalance holder = holders.get(account);
            if (holder != null) {
                take(account, balance, receipt.getSequence(), holder);
            }
            if (bus != null && LedgerAccounts.isPlayer(account)) {
                bus.publish(balanceMessage(account, balance, receipt.getSequence()));
            }
        });
        return receipt;
    }

    /** Applies another server's announcement to the player this server holds, if it holds them. */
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
        final LedgerBalance holder = heldHere.apply(account);
        if (holder != null) {
            take(account, balance, sequence, holder);
        }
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
