package me.mykindos.betterpvp.core.framework.economy.ledger;

import io.nats.client.Connection;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.net.LocalMessageBus;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A server that is the whole economy keeps its own ledger, and every other server asks the ledger service. */
class LedgerModuleTest {

    private final DatabaseLedgerJournal journal = mock(DatabaseLedgerJournal.class);
    private final NatsConnection nats = mock(NatsConnection.class);
    private final Core core = mock(Core.class);

    LedgerModuleTest() {
        final ExtendedYamlConfiguration config = mock(ExtendedYamlConfiguration.class);
        when(core.getConfig()).thenReturn(config);
        when(config.getOrSaveString(anyString(), anyString())).thenReturn("camp-1");
    }

    @Test
    void aServerThatIsTheWholeEconomyKeepsItsOwnLedger() {
        assertInstanceOf(InProcessLedger.class, LedgerModule.ledger(new RoleGate(ServerRole.ALL), journal, nats, core, new LocalMessageBus(() -> "camp-1"), () -> mock(ClientManager.class)));
    }

    @Test
    void aNetworkedServerAsksTheLedgerService() {
        final Connection connection = mock(Connection.class);
        when(connection.getStatus()).thenReturn(Connection.Status.CONNECTED);
        when(nats.isUsable()).thenReturn(true);
        when(nats.getConnection()).thenReturn(connection);
        when(nats.prefix()).thenReturn("bpvp");

        final Ledger ledger = LedgerModule.ledger(new RoleGate(ServerRole.CAMP), journal, nats, core, new LocalMessageBus(() -> "camp-1"), () -> mock(ClientManager.class));

        assertInstanceOf(ServiceLedger.class, ledger);
        assertTrue(ledger.isAvailable());
    }

    @Test
    void aNetworkedServerWithoutNatsMovesNoCoinsRatherThanKeepingItsOwnBalances() {
        when(nats.isUsable()).thenReturn(false);

        final Ledger ledger = LedgerModule.ledger(new RoleGate(ServerRole.CAMP), journal, nats, core, new LocalMessageBus(() -> "camp-1"), () -> mock(ClientManager.class));

        assertInstanceOf(ServiceLedger.class, ledger);
        assertFalse(ledger.isAvailable());

        // Answers come back on the main thread
        final ServerMock server = MockBukkit.mock();
        try {
            when(core.isEnabled()).thenReturn(true);
            final CompletableFuture<LedgerReceipt> answer = ledger.post(List.of(new Movement(
                    LedgerParty.system(LedgerAccounts.SHOP), LedgerParty.system(LedgerAccounts.WORLD), 5, "test")), null);
            server.getScheduler().performOneTick();

            assertEquals(LedgerStatus.UNAVAILABLE, answer.getNow(null).getStatus());
        } finally {
            MockBukkit.unmock();
        }
    }

}
