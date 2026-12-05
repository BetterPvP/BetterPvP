package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer.PropertyWrite;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.jooq.DSLContext;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A property write queued under one lease cannot overwrite what the next owner wrote. */
class ClientPropertyFenceTest {

    private static final long OLD_EPOCH = 1_000;
    private static final long NEW_EPOCH = 2_000;
    private static final int REALM = 1;

    private static Database database;
    private static DSLContext ctx;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "property_fence");
        ctx = database.getDslContext();
        ctx.execute("INSERT INTO realms (id, server, season) VALUES (?, 0, 0) ON CONFLICT DO NOTHING", REALM);
    }

    @AfterAll
    static void stop() {
        TestPostgres.close(database);
    }

    @Test
    void aLateWriteFromTheOldOwnerLosesToTheNewOwner() {
        final UUID player = player();
        final long client = id(player);
        fence(player, SessionProtocol.firstVersion(OLD_EPOCH));
        write(clientRow(client, player, "SIDEBAR", "OLD", ceiling(OLD_EPOCH)));

        // The new owner fences the player and writes
        fence(player, SessionProtocol.firstVersion(NEW_EPOCH));
        write(clientRow(client, player, "SIDEBAR", "NEW", ceiling(NEW_EPOCH)));

        // The old owner's writes that were still queued land last
        write(clientRow(client, player, "SIDEBAR", "STALE", ceiling(OLD_EPOCH)),
                clientRow(client, player, "TIPS", "STALE", ceiling(OLD_EPOCH)));

        assertEquals("NEW", clientValue(client, "SIDEBAR"));
        assertNull(clientValue(client, "TIPS"));
    }

    @Test
    void aLateGamerWriteFromTheOldOwnerLosesToTheNewOwner() {
        final UUID player = player();
        final long client = id(player);
        fence(player, SessionProtocol.firstVersion(NEW_EPOCH));
        write(gamerRow(client, player, "TIME_PLAYED", "50", ceiling(NEW_EPOCH)));

        write(gamerRow(client, player, "TIME_PLAYED", "10", ceiling(OLD_EPOCH)));

        assertEquals("50", gamerValue(client, "TIME_PLAYED"));
    }

    @Test
    void aWriteWithoutALeaseAlwaysLands() {
        final UUID player = player();
        final long client = id(player);
        fence(player, SessionProtocol.firstVersion(NEW_EPOCH));

        write(clientRow(client, player, "RANK_NOTE", "admin", null));

        assertEquals("admin", clientValue(client, "RANK_NOTE"));
    }

    @Test
    @DisplayName("one flush writes the players this server still owns and leaves out the one it lost")
    void oneFlushLeavesOutOnlyTheLostPlayer() {
        final UUID kept = player();
        final UUID lost = player();
        final UUID unsaved = player();
        fence(kept, SessionProtocol.firstVersion(OLD_EPOCH));
        fence(lost, SessionProtocol.firstVersion(NEW_EPOCH));

        write(clientRow(id(kept), kept, "SIDEBAR", "KEPT", ceiling(OLD_EPOCH)),
                gamerRow(id(kept), kept, "TIME_PLAYED", "5", ceiling(OLD_EPOCH)),
                clientRow(id(lost), lost, "SIDEBAR", "LOST", ceiling(OLD_EPOCH)),
                gamerRow(id(lost), lost, "TIME_PLAYED", "6", ceiling(OLD_EPOCH)),
                clientRow(id(lost), lost, "RANK_NOTE", "admin", null),
                // A player never saved under any lease has nothing to fence them
                clientRow(id(unsaved), unsaved, "SIDEBAR", "NEW", ceiling(OLD_EPOCH)));

        assertEquals("KEPT", clientValue(id(kept), "SIDEBAR"));
        assertEquals("5", gamerValue(id(kept), "TIME_PLAYED"));
        assertNull(clientValue(id(lost), "SIDEBAR"));
        assertNull(gamerValue(id(lost), "TIME_PLAYED"));
        assertEquals("admin", clientValue(id(lost), "RANK_NOTE"));
        assertEquals("NEW", clientValue(id(unsaved), "SIDEBAR"));
    }

    @Test
    @DisplayName("a new owner cannot fence the player between the flush's check and its write")
    void theCheckedFenceStaysLockedUntilTheFlushCommits() {
        final UUID player = player();
        fence(player, SessionProtocol.firstVersion(OLD_EPOCH));

        ctx.transaction(config -> {
            ClientSQLLayer.writeProperties(DSL.using(config), List.of(clientRow(id(player), player, "SIDEBAR", "OLD", ceiling(OLD_EPOCH))));
            // Another connection, as the new owner's server would use
            assertThrows(DataAccessException.class, () -> ctx.transaction(other -> {
                DSL.using(other).execute("SET LOCAL lock_timeout = '200ms'");
                DSL.using(other).execute("UPDATE player_states SET version = ? WHERE client = ?",
                        SessionProtocol.firstVersion(NEW_EPOCH), player);
            }));
        });

        fence(player, SessionProtocol.firstVersion(NEW_EPOCH));
        assertEquals("OLD", clientValue(id(player), "SIDEBAR"));
    }

    @Test
    @DisplayName("the same property twice in one flush writes the last value instead of failing the batch")
    void aRepeatedPropertyKeepsTheLastValue() {
        final UUID player = player();

        write(clientRow(id(player), player, "SIDEBAR", "FIRST", null), clientRow(id(player), player, "SIDEBAR", "SECOND", null));

        assertEquals("SECOND", clientValue(id(player), "SIDEBAR"));
    }

    private static void write(PropertyWrite... rows) {
        ctx.transaction(config -> ClientSQLLayer.writeProperties(DSL.using(config), List.of(rows)));
    }

    private static PropertyWrite clientRow(long client, UUID player, String property, String value, Long ceiling) {
        return new PropertyWrite(client, player, null, property, value, ceiling);
    }

    private static PropertyWrite gamerRow(long client, UUID player, String property, String value, Long ceiling) {
        return new PropertyWrite(client, player, REALM, property, value, ceiling);
    }

    /** A player with a client row, which the property tables reference. */
    private static UUID player() {
        final UUID player = UUID.randomUUID();
        ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", id(player), player.toString(), player.toString());
        return player;
    }

    private static long id(UUID player) {
        return player.getMostSignificantBits();
    }

    private static long ceiling(long epoch) {
        return SessionProtocol.firstVersion(epoch + 1);
    }

    private static void fence(UUID player, long version) {
        ctx.execute("INSERT INTO player_states VALUES (?, ?, 0, '{}') ON CONFLICT (client) DO UPDATE SET version = excluded.version",
                player, version);
    }

    private static String clientValue(long client, String property) {
        return (String) ctx.fetchValue("SELECT value FROM client_properties WHERE client = ? AND property = ?", client, property);
    }

    private static String gamerValue(long client, String property) {
        return (String) ctx.fetchValue("SELECT value FROM gamer_properties WHERE client = ? AND realm = ? AND property = ?",
                client, REALM, property);
    }
}
