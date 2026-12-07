package me.mykindos.betterpvp.ledger;

import lombok.AllArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One movement of coins from one account to another. A movement that paid for items, such as a shop trade, names the
 * item and how many of it, so the ledger says what the coins bought.
 */
@Value
@AllArgsConstructor
public class LedgerEntry {

    @NotNull String from;
    @NotNull String to;
    long amount;
    @NotNull String reason;
    /** The key of the item the coins paid for, such as {@code minecraft:cobblestone}, or {@code null}. */
    @Nullable String item;
    /** How many of {@link #item} changed hands, or {@code 0} when there is no item. */
    int quantity;

    public LedgerEntry(@NotNull String from, @NotNull String to, long amount, @NotNull String reason) {
        this(from, to, amount, reason, null, 0);
    }
}
