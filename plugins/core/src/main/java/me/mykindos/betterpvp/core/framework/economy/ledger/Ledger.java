package me.mykindos.betterpvp.core.framework.economy.ledger;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Every movement of coins goes through here. A player's {@code BALANCE} property, and any other held account's
 * cached balance, is what the ledger last said it is.
 * <p>
 * Futures complete on the main thread. A ledger that can answer at once completes them before returning, so code
 * that reacts in {@code thenAccept} runs in the same tick as the call.
 */
public interface Ledger {

    /**
     * Lands every movement or none of them.
     *
     * @param reference names the posting so it lands at most once across every server, such as {@code auction:12}.
     *                  The same movements under the same reference answer posted again without moving anything.
     */
    @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements, @Nullable String reference);

    /**
     * Lands every movement or none, as {@link #post(List, String)} does. A referenced posting whose answer is lost is
     * sent again until the ledger answers, so the receipt says whether it posted or was refused.
     *
     * @param stillWaiting runs once on the main thread if the first answer is lost, such as to tell a player their
     *                     payment is still going through
     */
    default @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements,
                                                           @Nullable String reference,
                                                           @Nullable Runnable stillWaiting) {
        return post(movements, reference);
    }

    /** Moves coins under a reference of its own, so the ledger can ask again after a lost answer without moving them twice. */
    default @NotNull CompletableFuture<LedgerReceipt> move(@NotNull LedgerParty from, @NotNull LedgerParty to,
                                                           long amount, @NotNull String reason) {
        return move(new Movement(from, to, amount, reason));
    }

    /** Lands one movement under a reference of its own, as {@link #move(LedgerParty, LedgerParty, long, String)} does. */
    default @NotNull CompletableFuture<LedgerReceipt> move(@NotNull Movement movement) {
        return post(List.of(movement), "move:" + UUID.randomUUID());
    }

    /** Brings a held account's cached balance in line with the ledger, which takes that balance if it has none. */
    @NotNull CompletableFuture<LedgerReceipt> open(@NotNull LedgerParty party);

    default @NotNull CompletableFuture<LedgerReceipt> open(@NotNull Gamer gamer) {
        return open(LedgerParty.of(gamer));
    }

    /**
     * Adds a kind of account this server caches the balance of, such as a clan's, so postings made on other servers
     * reach it. The holder answers null for an account this server does not hold, and is asked off the main thread.
     */
    default void hold(@NotNull Function<String, @Nullable LedgerBalance> holder) {
    }

    /** Whether a posting sent now could land. Anything a player should not lose to an outage asks first. */
    boolean isAvailable();
}
