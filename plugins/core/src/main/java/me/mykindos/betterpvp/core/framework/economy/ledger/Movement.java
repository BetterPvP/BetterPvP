package me.mykindos.betterpvp.core.framework.economy.ledger;

import lombok.AllArgsConstructor;
import lombok.Value;
import me.mykindos.betterpvp.ledger.LedgerEntry;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Coins moving between two parties, and the item they paid for when they bought or sold one. */
@Value
@AllArgsConstructor
public class Movement {

    @NotNull LedgerParty from;
    @NotNull LedgerParty to;
    long amount;
    @NotNull String reason;
    /** The key of the item the coins paid for, or {@code null}. */
    @Nullable String item;
    /** How many of {@link #item} changed hands, or {@code 0} when there is no item. */
    int quantity;

    public Movement(@NotNull LedgerParty from, @NotNull LedgerParty to, long amount, @NotNull String reason) {
        this(from, to, amount, reason, null, 0);
    }

    public @NotNull LedgerEntry toEntry() {
        return new LedgerEntry(from.getAccount(), to.getAccount(), amount, reason, item, quantity);
    }

    static @NotNull LedgerPosting posting(@NotNull List<Movement> movements, @Nullable String reference) {
        return new LedgerPosting(movements.stream().map(Movement::toEntry).toList(), reference);
    }
}
