package me.mykindos.betterpvp.ledger.service;

import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerEntry;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** What the store refuses before touching Postgres, and how it treats Postgres failing. */
class PostgresLedgerStoreFailureTest {

    private static final LedgerPosting SALE = LedgerPosting.of(new LedgerEntry(LedgerAccounts.SHOP, "player:a", 5, "shop.sell"));

    private final DataSource dataSource = mock(DataSource.class);
    private final PostgresLedgerStore store = new PostgresLedgerStore(dataSource);

    @Test
    void aMalformedPostingIsInvalidWithoutAConnection() throws SQLException {
        assertEquals(LedgerStatus.INVALID, store.post(LedgerPosting.of(
                new LedgerEntry("player:a", "player:a", 5, "self"))).getStatus());
        verify(dataSource, never()).getConnection();
    }

    @Test
    void onlyAHeldAccountWithANonNegativeBalanceCanBeOpened() throws SQLException {
        assertEquals(LedgerStatus.INVALID, store.open(LedgerAccounts.SHOP, 100).getStatus());
        assertEquals(LedgerStatus.INVALID, store.open("player:a", -1).getStatus());
        verify(dataSource, never()).getConnection();
    }

    @Test
    void aTransactionPostgresAbortsIsRetriedUpToFiveTimes() throws SQLException {
        when(dataSource.getConnection()).thenThrow(new SQLException("deadlock", "40P01"));

        assertThrows(IllegalStateException.class, () -> store.post(SALE));
        verify(dataSource, times(5)).getConnection();
    }

    @Test
    void anyOtherDatabaseFailureFailsAtOnce() throws SQLException {
        when(dataSource.getConnection()).thenThrow(new SQLException("disk full", "53100"));

        assertThrows(IllegalStateException.class, () -> store.post(SALE));
        verify(dataSource, times(1)).getConnection();
    }

    @Test
    void workThatFailsMidwayIsRolledBack() throws SQLException {
        final Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenThrow(new SQLException("broken", "XX000"));

        assertThrows(IllegalStateException.class, () -> store.post(SALE));
        verify(connection).rollback();
        verify(connection, never()).commit();
    }

    @Test
    void aBalanceThatCannotBeReadFails() throws SQLException {
        when(dataSource.getConnection()).thenThrow(new SQLException("down", "08001"));

        assertThrows(IllegalStateException.class, () -> store.balance("player:a"));
    }

}
