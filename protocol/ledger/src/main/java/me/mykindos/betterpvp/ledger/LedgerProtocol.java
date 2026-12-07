package me.mykindos.betterpvp.ledger;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The ledger's requests and replies as flat string maps, the payload every message bus carries.
 */
public final class LedgerProtocol {

    /** Posts a {@link LedgerPosting}. Answers a {@link LedgerReceipt}. */
    public static final String POST = "ledger.post";

    /**
     * Opens a player or clan account with an opening balance if it has none, and answers a {@link LedgerReceipt}
     * holding its balance either way. The opening balance is how a server's existing balances move into the ledger
     * the first time it sees a player or clan.
     */
    public static final String OPEN = "ledger.open";

    /**
     * Published by the server that posted, with a player account's new balance and the receipt's sequence, so every
     * server holding that player can follow it. A balance is never sent back.
     */
    public static final String BALANCE = "ledger.balance";

    private static final String BALANCE_PREFIX = "balance.";
    /** More entries than any posting needs, so a payload claiming more is refused. */
    private static final int MAX_ENTRIES = 256;

    private LedgerProtocol() {
    }

    public static @NotNull Map<String, String> encode(@NotNull LedgerPosting posting) {
        final Map<String, String> map = new HashMap<>();
        final List<LedgerEntry> entries = posting.getEntries();
        map.put("count", Integer.toString(entries.size()));
        for (int i = 0; i < entries.size(); i++) {
            final LedgerEntry entry = entries.get(i);
            map.put(i + ".from", entry.getFrom());
            map.put(i + ".to", entry.getTo());
            map.put(i + ".amount", Long.toString(entry.getAmount()));
            map.put(i + ".reason", entry.getReason());
            if (entry.getItem() != null) {
                map.put(i + ".item", entry.getItem());
                map.put(i + ".quantity", Integer.toString(entry.getQuantity()));
            }
        }
        if (posting.getReference() != null) {
            map.put("reference", posting.getReference());
        }
        return map;
    }

    /** @throws IllegalArgumentException if the map is not a posting */
    public static @NotNull LedgerPosting decodePosting(@NotNull Map<String, String> map) {
        final int count = Integer.parseInt(required(map, "count"));
        // Each entry takes four keys, so a count the payload cannot hold is refused before anything is sized from it
        if (count < 0 || count > MAX_ENTRIES || count > (map.size() - 1) / 4) {
            throw new IllegalArgumentException("count " + count + " does not match the payload");
        }
        final List<LedgerEntry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            // An entry from a server that sends no item reads as paying for nothing
            final String item = map.get(i + ".item");
            final int quantity = item == null ? 0 : Integer.parseInt(required(map, i + ".quantity"));
            entries.add(new LedgerEntry(required(map, i + ".from"), required(map, i + ".to"),
                    Long.parseLong(required(map, i + ".amount")), required(map, i + ".reason"), item, quantity));
        }
        return new LedgerPosting(List.copyOf(entries), map.get("reference"));
    }

    public static @NotNull Map<String, String> encodeOpen(@NotNull String account, long opening) {
        final Map<String, String> map = new HashMap<>();
        map.put("account", account);
        map.put("opening", Long.toString(opening));
        return map;
    }

    public static @NotNull String openAccount(@NotNull Map<String, String> map) {
        return required(map, "account");
    }

    public static long openingBalance(@NotNull Map<String, String> map) {
        return Long.parseLong(required(map, "opening"));
    }

    public static @NotNull Map<String, String> encode(@NotNull LedgerReceipt receipt) {
        final Map<String, String> map = new HashMap<>();
        map.put("status", receipt.getStatus().name());
        map.put("sequence", Long.toString(receipt.getSequence()));
        receipt.getBalances().forEach((account, balance) -> map.put(BALANCE_PREFIX + account, Long.toString(balance)));
        return map;
    }

    /** @throws IllegalArgumentException if the map is not a receipt */
    public static @NotNull LedgerReceipt decodeReceipt(@NotNull Map<String, String> map) {
        final LedgerStatus status = LedgerStatus.valueOf(required(map, "status"));
        final Map<String, Long> balances = new HashMap<>();
        map.forEach((key, value) -> {
            if (key.startsWith(BALANCE_PREFIX)) {
                balances.put(key.substring(BALANCE_PREFIX.length()), Long.parseLong(value));
            }
        });
        return new LedgerReceipt(status, Map.copyOf(balances), Long.parseLong(map.getOrDefault("sequence", "0")));
    }

    public static @NotNull Map<String, String> encodeBalance(@NotNull String account, long balance, long sequence) {
        return Map.of("account", account, "balance", Long.toString(balance), "sequence", Long.toString(sequence));
    }

    /** @throws IllegalArgumentException if the map is not a balance */
    public static @NotNull String balanceAccount(@NotNull Map<String, String> map) {
        return required(map, "account");
    }

    /** @throws IllegalArgumentException if the map is not a balance */
    public static long balanceAmount(@NotNull Map<String, String> map) {
        return Long.parseLong(required(map, "balance"));
    }

    /** @throws IllegalArgumentException if the map is not a balance */
    public static long balanceSequence(@NotNull Map<String, String> map) {
        return Long.parseLong(required(map, "sequence"));
    }

    private static @NotNull String required(@NotNull Map<String, String> map, @NotNull String key) {
        final String value = map.get(key);
        if (value == null) {
            throw new IllegalArgumentException("missing " + key);
        }
        return value;
    }
}
