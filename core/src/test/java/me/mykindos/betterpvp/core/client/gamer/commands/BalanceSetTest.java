package me.mykindos.betterpvp.core.client.gamer.commands;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.core.framework.economy.ledger.LostAnswerTransport;
import me.mykindos.betterpvp.core.framework.economy.ledger.ServiceLedger;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Setting a balance lands on the amount asked for, whatever this server's copy of it said. */
class BalanceSetTest {

    private final LostAnswerTransport service = new LostAnswerTransport();
    private final UUID steve = UUID.randomUUID();

    @Test
    void aBalanceSetOnAServerWithAStaleCopyEndsAtTheAmountAskedFor() {
        final ServiceLedger spawn = service.ledger();
        final ServiceLedger camp = service.ledger();
        final Gamer onSpawn = gamer(100);
        spawn.open(onSpawn).join();

        // Another server posts 50 to Steve, and this server's copy is not told
        camp.move(LedgerParty.system(LedgerAccounts.SHOP), LedgerParty.of(gamer(100)), 50, "shop.sell").join();
        assertEquals(100, onSpawn.getBalance());

        BalanceCommand.setBalance(spawn, onSpawn, 1_000, "admin.set").join();

        assertEquals(1_000, service.balance(LedgerAccounts.player(steve)));
        assertEquals(1_000, onSpawn.getBalance());
    }

    /** Steve as one server caches him, starting from {@code balance}. */
    private Gamer gamer(long balance) {
        final AtomicLong cached = new AtomicLong(balance);
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getUniqueId()).thenReturn(steve);
        when(gamer.getBalance()).thenAnswer(call -> (int) cached.get());
        doAnswer(call -> {
            cached.set(((Number) call.getArgument(1)).longValue());
            return null;
        }).when(gamer).saveProperty(eq(GamerProperty.BALANCE), any());
        return gamer;
    }
}
