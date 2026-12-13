package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerBalance;
import me.mykindos.betterpvp.core.framework.economy.ledger.Movement;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Posts to the ledger service, where every server's clan balances live.
 * <p>
 * The ledger opens a clan's account before it first moves its coins, and follows the clan balances other servers
 * post, because this bank tells it which clans this server holds.
 * <p>
 * The balance a clan loads with is only this server's last copy, so every clan's account is opened as soon as it
 * loads, which answers with the ledger's balance. A clan whose account could not be opened is tried again later.
 */
@Singleton
public class ServiceClanBank implements ClanBank {

    private final Clans clans;
    private final Ledger ledger;
    private final ClanManager clanManager;

    @Inject
    ServiceClanBank(@NotNull Clans clans, @NotNull Ledger ledger, @NotNull ClanManager clanManager) {
        this.clans = clans;
        this.ledger = ledger;
        this.clanManager = clanManager;
    }

    @Override
    public void start() {
        ledger.hold(this::heldHere);
    }

    @Override
    public @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements,
                                                          @Nullable String reference) {
        return ledger.post(movements, reference);
    }

    @Override
    public void sync(@NotNull Collection<Clan> loaded) {
        for (Clan clan : List.copyOf(loaded)) {
            ledger.open(account(clan)).thenAccept(receipt -> {
                if (!receipt.isPosted() && clans.isEnabled()) {
                    UtilServer.runTaskLater(clans, () -> clanManager.getClanById(clan.getId())
                            .ifPresent(current -> sync(List.of(current))), 20L * 30);
                }
            });
        }
    }

    /** The cached balance of a clan this server has loaded. Asked on the bus thread, so it only reads. */
    @Nullable LedgerBalance heldHere(@NotNull String account) {
        if (!LedgerAccounts.isClan(account)) {
            return null;
        }
        final long id;
        try {
            id = LedgerAccounts.clanOf(account);
        } catch (IllegalArgumentException ex) {
            return null;
        }
        return clanManager.getClanById(id).map(clan -> account(clan).getBalance()).orElse(null);
    }
}
