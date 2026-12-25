package me.mykindos.betterpvp.clans.service;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Each op that changes what a clan is records one clan event in the op's transaction, and a refused op records none. */
@Testcontainers
class ClanEventsTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");
    private static final UUID STEVE = UUID.randomUUID();
    private static final UUID ALEX = UUID.randomUUID();
    private static HikariDataSource dataSource;

    private ClanStore store;

    @BeforeAll
    static void createSchema() throws Exception {
        final HikariConfig config = new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(POSTGRES.getUsername());
        config.setPassword(POSTGRES.getPassword());
        dataSource = new HikariDataSource(config);
        ClanServiceTest.createTables(dataSource);
    }

    @AfterAll
    static void closeDataSource() {
        dataSource.close();
    }

    @BeforeEach
    void startFresh() throws Exception {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("TRUNCATE clans, clan_events, clients CASCADE");
            statement.execute("INSERT INTO clients (id, uuid, name) VALUES (101, '" + STEVE + "', 'Steve'),"
                    + " (102, '" + ALEX + "', 'Alex')");
        }
        store = new ClanStore(dataSource);
    }

    @Test
    void eachOpThatChangesAClanRecordsOneEventWithItsActorAndTarget() throws Exception {
        apply(op(ClanOp.CREATE, 1).name("Wolves").realm(2).member(STEVE));
        apply(op(ClanOp.CREATE, 2).name("Bears").realm(2));
        apply(op(ClanOp.MEMBER_ADD, 1).member(ALEX).rank("RECRUIT"));
        apply(op(ClanOp.MEMBER_PROMOTE, 1).member(ALEX).rank("RECRUIT").actor(STEVE));
        apply(op(ClanOp.MEMBER_DEMOTE, 1).member(ALEX).rank("MEMBER").actor(STEVE));
        apply(op(ClanOp.RENAME, 1).name("Dire Wolves").actor(STEVE));
        apply(op(ClanOp.ALLY, 1).other(2L).actor(STEVE));
        apply(op(ClanOp.TRUST, 1).other(2L).flag(true).actor(STEVE));
        apply(op(ClanOp.TRUST, 1).other(2L).flag(false).actor(STEVE));
        apply(op(ClanOp.UNALLY, 1).other(2L).actor(STEVE));
        apply(op(ClanOp.ENEMY, 1).other(2L).actor(STEVE));
        apply(op(ClanOp.UNENEMY, 1).other(2L).actor(STEVE));
        apply(op(ClanOp.CLAIM, 1).value("world/ 1/ 2").actor(STEVE));
        apply(op(ClanOp.UNCLAIM, 1).value("world/ 1/ 2").actor(STEVE));
        apply(op(ClanOp.CORE, 1).value("world, 1, 2, 3").actor(STEVE));
        apply(op(ClanOp.LEADER_TRANSFER, 1).member(ALEX).value(STEVE.toString()));
        apply(op(ClanOp.MEMBER_REMOVE, 1).member(STEVE).actor(ALEX));
        apply(op(ClanOp.MEMBER_REMOVE, 1).member(ALEX).actor(ALEX));
        apply(op(ClanOp.ENEMY, 1).other(2L).actor(STEVE));
        apply(op(ClanOp.PILLAGE, 1).other(2L).value(Long.toString(System.currentTimeMillis() + 60_000)));
        apply(op(ClanOp.DISBAND, 1).actor(STEVE));

        final List<Map<String, Object>> events = events(1);
        assertEquals(List.of("CREATE", "JOIN", "PROMOTE", "DEMOTE", "RENAME", "ALLIANCE_ACCEPT", "TRUST_ACCEPT",
                "TRUST_REMOVE", "ALLIANCE_REMOVE", "ENEMY", "NEUTRAL_ACCEPT", "CLAIM", "UNCLAIM", "SETCORE",
                "LEADER_TRANSFER", "KICK", "LEAVE", "ENEMY", "PILLAGE", "DISBAND"),
                events.stream().map(event -> event.get("type")).toList());

        assertEvent(events.get(0), 101L, null, null, "{\"rank\": \"LEADER\", \"clan_name\": \"Wolves\"}");
        assertEvent(events.get(1), 102L, null, null, "{\"rank\": \"RECRUIT\", \"clan_name\": \"Wolves\"}");
        assertEvent(events.get(2), 101L, 102L, null, "{\"rank\": \"MEMBER\", \"clan_name\": \"Wolves\"}");
        assertEvent(events.get(4), 101L, null, null, "{\"clan_name\": \"Dire Wolves\"}");
        assertEvent(events.get(5), 101L, null, 2L,
                "{\"clan_name\": \"Dire Wolves\", \"target_clan_name\": \"Bears\"}");
        assertEvent(events.get(11), 101L, null, null, "{\"chunk\": \"world/ 1/ 2\", \"clan_name\": \"Dire Wolves\"}");
        assertEvent(events.get(13), 101L, null, null,
                "{\"location\": \"world, 1, 2, 3\", \"clan_name\": \"Dire Wolves\"}");
        assertEvent(events.get(14), 101L, 102L, null, "{\"rank\": \"LEADER\", \"clan_name\": \"Dire Wolves\"}");
        assertEvent(events.get(15), 102L, 101L, null, "{\"clan_name\": \"Dire Wolves\"}");
        assertEvent(events.get(16), 102L, null, null, "{\"clan_name\": \"Dire Wolves\"}");
        assertEvent(events.get(18), null, null, 2L,
                "{\"clan_name\": \"Dire Wolves\", \"target_clan_name\": \"Bears\"}");
        // Read before the clan was deleted, so the history still names it
        assertEvent(events.get(19), 101L, null, null, "{\"clan_name\": \"Dire Wolves\"}");
        assertEquals(List.of("CREATE"), events(2).stream().map(event -> event.get("type")).toList());
    }

    @Test
    void anOpThatOnlyKeepsAClansStateRecordsNothing() throws Exception {
        apply(op(ClanOp.CREATE, 1).name("Wolves").realm(2).member(STEVE));
        apply(op(ClanOp.CREATE, 2).name("Bears").realm(2));
        apply(op(ClanOp.ENEMY, 1).other(2L).actor(STEVE));
        final int before = events(1).size();

        apply(op(ClanOp.PROPERTIES, 1).properties(Map.of("POINTS", "3")));
        apply(op(ClanOp.PROPERTIES_ADD, 1).properties(Map.of("ENERGY", "5")));
        apply(op(ClanOp.ENERGY_DRAIN, 1).clans(List.of(1L)).value("1"));
        apply(op(ClanOp.BANNER, 1).value("banner"));
        apply(op(ClanOp.VAULT, 1).value("vault"));
        apply(op(ClanOp.MAILBOX, 1).value("mailbox"));
        apply(op(ClanOp.CAMP_PERMISSION, 1).scope("CLAN").rank("MEMBER").action("BUILD").flag(true));
        apply(op(ClanOp.DOMINANCE, 1).other(2L).value("10"));
        apply(op(ClanOp.DOMINANCE_KILL, 1).other(2L).value("5"));

        assertEquals(before, events(1).size());
    }

    @Test
    void aRefusedOpRecordsNothing() throws Exception {
        apply(op(ClanOp.CREATE, 1).name("Wolves").realm(2).member(STEVE));
        apply(op(ClanOp.CREATE, 2).name("Bears").realm(2).member(ALEX));

        assertThrows(ClanRefusal.class, () -> store.apply(op(ClanOp.CREATE, 3).name("wolves").realm(2).build()));
        assertThrows(ClanRefusal.class, () -> store.apply(op(ClanOp.MEMBER_ADD, 1).member(ALEX).rank("RECRUIT")
                .build()));
        assertThrows(ClanRefusal.class, () -> store.apply(op(ClanOp.TRUST, 1).other(2L).flag(true).actor(STEVE)
                .build()));
        assertThrows(ClanRefusal.class, () -> store.apply(op(ClanOp.RENAME, 9).name("Ghosts").actor(STEVE).build()));

        assertEquals(List.of("CREATE"), events(1).stream().map(event -> event.get("type")).toList());
        assertTrue(events(3).isEmpty());
        assertTrue(events(9).isEmpty());
    }

    private void apply(ClanMutation.ClanMutationBuilder mutation) throws Exception {
        store.apply(mutation.build());
    }

    private static ClanMutation.ClanMutationBuilder op(ClanOp op, long clan) {
        return ClanMutation.builder().op(op).clan(clan);
    }

    private static void assertEvent(Map<String, Object> event, Long actor, Long target, Long targetClan, String data) {
        assertEquals(actor, event.get("actor"), "actor of " + event.get("type"));
        assertEquals(target, event.get("target_client"), "target of " + event.get("type"));
        assertEquals(targetClan, event.get("target_clan"), "target clan of " + event.get("type"));
        assertEquals(data, event.get("data"), "data of " + event.get("type"));
    }

    private static List<Map<String, Object>> events(long clan) throws Exception {
        final List<Map<String, Object>> events = new ArrayList<>();
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT type, actor, target_client, target_clan, data::text"
                     + " FROM clan_events WHERE clan = " + clan + " ORDER BY id")) {
            while (result.next()) {
                final Map<String, Object> event = new HashMap<>();
                event.put("type", result.getString(1));
                event.put("actor", (Long) result.getObject(2));
                event.put("target_client", (Long) result.getObject(3));
                event.put("target_clan", (Long) result.getObject(4));
                event.put("data", result.getString(5));
                events.add(event);
            }
        }
        return events;
    }
}
