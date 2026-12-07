package me.mykindos.betterpvp.clans.service;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import io.nats.client.Nats;
import me.mykindos.betterpvp.clans.protocol.ClanChange;
import me.mykindos.betterpvp.clans.protocol.ClanDrains;
import me.mykindos.betterpvp.clans.protocol.ClanMembership;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.clans.protocol.ClanReply;
import me.mykindos.betterpvp.clans.protocol.ClanTopics;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.Subjects;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class ClanServiceTest {

    private static final Set<String> CLAN_TABLES = Set.of("clans", "clan_metadata", "clan_members", "clan_alliances",
            "clan_enemies", "clan_camp_permissions", "clan_properties", "clan_territory", "clan_energy_drains",
                "clan_change_sequence", "clan_pillages", "clan_requests", "clan_events");
    private static final Path MIGRATIONS = Path.of(System.getProperty("repo.root"), "plugins/clans/src/main/resources/clans-migrations/postgres");

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @Container
    private static final GenericContainer<?> NATS = new GenericContainer<>("nats:2.10-alpine")
            .withExposedPorts(4222)
            .waitingFor(Wait.forLogMessage(".*Server is ready.*", 1));

    private static final String PREFIX = "test";
    private static final EnvelopeCodec CODEC = new EnvelopeCodec();
    private static HikariDataSource dataSource;

    private Connection serviceConnection;
    private ClanService service;
    private final List<Connection> servers = new ArrayList<>();

    @BeforeAll
    static void createSchema() throws Exception {
        final HikariConfig config = new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(POSTGRES.getUsername());
        config.setPassword(POSTGRES.getPassword());
        dataSource = new HikariDataSource(config);
        createTables(dataSource);
    }

    /** The clan tables as the plugin's migrations create them, and the core tables the store reads. */
    static void createTables(HikariDataSource dataSource) throws Exception {
        try (java.sql.Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            for (String table : clanTableDefinitions()) {
                statement.execute(table);
            }
            // Core owns these tables. Realm 1 is the old season of "network" and realm 2 the newest.
            statement.execute("CREATE TABLE servers (id SMALLINT NOT NULL UNIQUE, name VARCHAR(255) PRIMARY KEY)");
            statement.execute("CREATE TABLE realms (id INTEGER PRIMARY KEY, server SMALLINT NOT NULL, season SMALLINT NOT NULL)");
            statement.execute("INSERT INTO servers (id, name) VALUES (50, 'network'), (51, 'elsewhere')");
            statement.execute("INSERT INTO realms (id, server, season) VALUES (1, 50, 1), (2, 50, 2), (3, 51, 7)");
            statement.execute("CREATE TABLE clients (id BIGINT PRIMARY KEY, uuid VARCHAR(36) NOT NULL UNIQUE,"
                    + " name VARCHAR(64) NOT NULL)");
        }
    }

    @AfterAll
    static void closeDataSource() {
        dataSource.close();
    }

    @BeforeEach
    void startService() throws Exception {
        try (java.sql.Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("TRUNCATE clans CASCADE");
        }
        serviceConnection = connect();
        service = new ClanService(serviceConnection, new ClanStore(dataSource), PREFIX);
        service.start();
        serviceConnection.flush(Duration.ofSeconds(2));
    }

    @AfterEach
    void stopService() throws InterruptedException {
        service.stop();
        serviceConnection.close();
        for (Connection server : servers) {
            server.close();
        }
        servers.clear();
    }

    @Test
    void twoServersEditingTheSameClanAtOnceBothApplyInOrder() throws Exception {
        final Connection first = server();
        final Connection second = server();
        final Connection watcher = server();
        final long clan = 1L;
        final UUID shared = UUID.randomUUID();
        assertTrue(send(first, create(clan, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(first, member(ClanOp.MEMBER_ADD, clan, shared, "RECRUIT")).isApplied());

        final List<Long> announced = Collections.synchronizedList(new ArrayList<>());
        final Dispatcher dispatcher = watcher.createDispatcher(message -> announced.add(change(message).getSequence()));
        dispatcher.subscribe(Subjects.bus(PREFIX, ClanTopics.CHANGED));
        watcher.flush(Duration.ofSeconds(2));

        final int perServer = 15;
        final CountDownLatch start = new CountDownLatch(1);
        final CompletableFuture<List<ClanReply>> fromFirst = editConcurrently(first, clan, shared, perServer, start);
        final CompletableFuture<List<ClanReply>> fromSecond = editConcurrently(second, clan, shared, perServer, start);
        start.countDown();

        final List<ClanReply> replies = new ArrayList<>(fromFirst.get(10, TimeUnit.SECONDS));
        replies.addAll(fromSecond.get(10, TimeUnit.SECONDS));
        assertTrue(replies.stream().allMatch(ClanReply::isApplied), () -> "Refused: " + replies);

        final Set<Long> sequences = new HashSet<>();
        replies.forEach(reply -> sequences.add(reply.getSequence()));
        assertEquals(replies.size(), sequences.size(), "Every mutation gets its own place in the order");

        awaitSize(announced, replies.size());
        for (int i = 1; i < announced.size(); i++) {
            assertEquals(announced.get(i - 1) + 1, announced.get(i), "Changes are announced in the order they applied");
        }

        // Leader, the shared recruit, and every member each server added.
        assertEquals(2 + 2 * perServer, count("SELECT COUNT(*) FROM clan_members WHERE clan = " + clan));
        // Both servers promoted the shared recruit once, and both promotions landed.
        assertEquals("ADMIN", text("SELECT rank FROM clan_members WHERE member = '" + shared + "'"));
    }

    @Test
    void aChangeOnOneServerShowsOnAnotherWithinASecond() throws Exception {
        final Connection first = server();
        final Connection second = server();
        assertTrue(send(first, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(first, create(2L, "Bravo", UUID.randomUUID())).isApplied());

        final CountDownLatch seen = new CountDownLatch(1);
        final AtomicLong seenAfter = new AtomicLong();
        final long[] sentAt = new long[1];
        final Dispatcher dispatcher = second.createDispatcher(message -> {
            final ClanChange change = change(message);
            if (change.getOp() == ClanOp.ALLY && change.getClans().containsAll(List.of(1L, 2L))
                    && count("SELECT COUNT(*) FROM clan_alliances WHERE clan = 2 AND ally_clan = 1") == 1) {
                seenAfter.set(System.nanoTime() - sentAt[0]);
                seen.countDown();
            }
        });
        dispatcher.subscribe(Subjects.bus(PREFIX, ClanTopics.CHANGED));
        second.flush(Duration.ofSeconds(2));

        sentAt[0] = System.nanoTime();
        assertTrue(send(first, ClanMutation.builder().op(ClanOp.ALLY).clan(1L).other(2L).build()).isApplied());

        assertTrue(seen.await(1, TimeUnit.SECONDS), "The other server read the alliance within a second");
        assertTrue(Duration.ofNanos(seenAfter.get()).compareTo(Duration.ofSeconds(1)) < 0);
    }

    @Test
    void aPropertyBannerOrVaultChangedOnOneServerShowsOnAnotherWithinASecond() throws Exception {
        final Connection first = server();
        final Connection second = server();
        assertTrue(send(first, create(1L, "Alpha", UUID.randomUUID())).isApplied());

        assertShowsWithinASecond(first, second,
                ClanMutation.builder().op(ClanOp.PROPERTIES).clan(1L).properties(Map.of("ENERGY", "4200")).build(),
                "SELECT value FROM clan_properties WHERE clan = 1 AND property = 'ENERGY'", "4200");
        assertShowsWithinASecond(first, second,
                ClanMutation.builder().op(ClanOp.BANNER).clan(1L).value("banner-bytes").build(),
                "SELECT banner FROM clan_metadata WHERE clan = 1", "banner-bytes");
        assertShowsWithinASecond(first, second,
                ClanMutation.builder().op(ClanOp.VAULT).clan(1L).value("vault-items").build(),
                "SELECT vault FROM clan_metadata WHERE clan = 1", "vault-items");
    }

    @Test
    void aChunkClaimedByAnotherClanIsRefused() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        final String chunk = "world/ 4/ -2";

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.CLAIM).clan(1L).value(chunk).build()).isApplied());
        assertFalse(send(server, ClanMutation.builder().op(ClanOp.CLAIM).clan(2L).value(chunk).build()).isApplied());
        assertEquals("1", text("SELECT clan FROM clan_territory WHERE chunk = '" + chunk + "'"));

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.UNCLAIM).clan(1L).value(chunk).build()).isApplied());
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.CLAIM).clan(2L).value(chunk).build()).isApplied());
    }

    @Test
    void dominanceIsSetForOneSideOfAnEnmity() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertFalse(send(server, ClanMutation.builder().op(ClanOp.DOMINANCE).clan(1L).other(2L).value("20").build())
                .isApplied(), "Clans that are not enemies have no dominance");
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.ENEMY).clan(1L).other(2L).build()).isApplied());

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.DOMINANCE).clan(1L).other(2L).value("20").build())
                .isApplied());

        assertEquals(20, count("SELECT dominance FROM clan_enemies WHERE clan = 1 AND enemy_clan = 2"));
        assertEquals(0, count("SELECT dominance FROM clan_enemies WHERE clan = 2 AND enemy_clan = 1"));
    }

    @Test
    void countersAddToWhatIsStoredAndStayInBounds() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, add(1L, Map.of("ENERGY", "99000", "POINTS", "5", "EXPERIENCE", "1.5"))).isApplied());

        assertTrue(send(server, add(1L, Map.of("ENERGY", "2000", "POINTS", "-9", "EXPERIENCE", "2.25"))).isApplied());

        assertEquals("100000", text("SELECT value FROM clan_properties WHERE clan = 1 AND property = 'ENERGY'"));
        assertEquals("0", text("SELECT value FROM clan_properties WHERE clan = 1 AND property = 'POINTS'"));
        assertEquals(3.75, Double.parseDouble(
                text("SELECT value FROM clan_properties WHERE clan = 1 AND property = 'EXPERIENCE'")));
        assertFalse(send(server, add(1L, Map.of("NO_DOMINANCE_COOLDOWN", "5"))).isApplied(),
                "Only counters are added to");
        assertFalse(send(server, add(1L, Map.of("ENERGY", "lots"))).isApplied());
    }

    @Test
    void energyDrainsOncePerPeriodByTheClansTerritory() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        for (int chunk = 0; chunk < 3; chunk++) {
            assertTrue(send(server, ClanMutation.builder().op(ClanOp.CLAIM).clan(1L).value("world/" + chunk + "/0")
                    .build()).isApplied());
        }

        final ClanReply drained = send(server, drain("40", 1L));
        final ClanReply again = send(server(), drain("40", 1L));
        final ClanReply earlier = send(server, drain("39", 1L));

        // Three chunks drain 3 * 25 / 12 from the energy a clan has before any is stored
        assertTrue(drained.isApplied());
        assertEquals(Map.of(1L, 9993), ClanDrains.decode(drained.getValue()));
        assertFalse(again.isApplied(), "A second server asking for the same period drains nothing");
        assertFalse(earlier.isApplied());
        assertEquals("9993", text("SELECT value FROM clan_properties WHERE clan = 1 AND property = 'ENERGY'"));
        assertEquals(Map.of(1L, 9987), ClanDrains.decode(send(server, drain("41", 1L)).getValue()));
        assertFalse(send(server, drain("soon", 1L)).isApplied());
    }

    @Test
    void oneDrainRequestDrainsEveryClanItNamesAndAnnouncesThemTogether() throws Exception {
        final Connection first = server();
        final Connection second = server();
        assertTrue(send(first, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(first, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertTrue(send(first, create(3L, "Charlie", UUID.randomUUID())).isApplied());
        // Clan 3 was drained already this period, by a server that saw it offline first
        assertTrue(send(first, drain("50", 3L)).isApplied());

        final List<ClanChange> drains = new CopyOnWriteArrayList<>();
        final Dispatcher dispatcher = second.createDispatcher(message -> {
            final ClanChange change = change(message);
            if (change.getOp() == ClanOp.ENERGY_DRAIN) {
                drains.add(change);
            }
        });
        dispatcher.subscribe(Subjects.bus(PREFIX, ClanTopics.CHANGED));
        second.flush(Duration.ofSeconds(2));

        // Clan 4 was disbanded since the server looked
        final ClanReply drained = send(first, drain("50", 1L, 2L, 3L, 4L));
        final ClanReply again = send(second, drain("50", 1L, 2L, 3L, 4L));

        assertTrue(drained.isApplied());
        assertEquals(Map.of(1L, 9997, 2L, 9997), ClanDrains.decode(drained.getValue()));
        assertFalse(again.isApplied(), "Every clan it names was drained this period");
        Thread.sleep(500);
        assertEquals(1, drains.size(), drains.toString());
        assertEquals(Set.of(1L, 2L), Set.copyOf(drains.getFirst().getClans()));
        assertEquals(Map.of(1L, 9997, 2L, 9997), ClanDrains.decode(drains.getFirst().getValue()),
                "Servers take the energy left from the announcement, without reading the clans again");
        second.closeDispatcher(dispatcher);
    }

    @Test
    void aRequestAskedAgainIsAnsweredAsBeforeAndAppliedOnce() throws Exception {
        final Connection first = server();
        final Connection second = server();
        assertTrue(send(first, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(first, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertTrue(send(first, ClanMutation.builder().op(ClanOp.ENEMY).clan(1L).other(2L).build()).isApplied());

        final List<ClanChange> changes = new CopyOnWriteArrayList<>();
        final Dispatcher dispatcher = second.createDispatcher(message -> changes.add(change(message)));
        dispatcher.subscribe(Subjects.bus(PREFIX, ClanTopics.CHANGED));
        second.flush(Duration.ofSeconds(2));

        final ClanMutation added = add(1L, Map.of("POINTS", "5")).toBuilder().request("add-1").build();
        final ClanReply applied = send(first, added);
        final ClanReply repeated = send(second, added);
        final ClanMutation killed = kill(1L, 2L, "6").toBuilder().request("kill-1").build();
        final ClanReply kill = send(first, killed);
        final ClanReply killAgain = send(first, killed);

        assertTrue(repeated.isApplied());
        assertEquals(applied.getSequence(), repeated.getSequence(), "A repeat is answered with the first answer");
        assertEquals("5", text("SELECT value FROM clan_properties WHERE clan = 1 AND property = 'POINTS'"));
        assertEquals(kill.getSequence(), killAgain.getSequence());
        assertEquals(6, count("SELECT dominance FROM clan_enemies WHERE clan = 1 AND enemy_clan = 2"));
        Thread.sleep(500);
        assertEquals(List.of(applied.getSequence(), kill.getSequence()),
                changes.stream().map(ClanChange::getSequence).toList(), "A repeat is not announced again");
        second.closeDispatcher(dispatcher);
    }

    @Test
    void propertiesSetAndAddedTogetherLandAsOneChange() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, add(1L, Map.of("POINTS", "5"))).isApplied());

        final ClanReply both = send(server, ClanMutation.builder().op(ClanOp.PROPERTIES).clan(1L)
                .properties(Map.of("NO_DOMINANCE_COOLDOWN", "7")).amounts(Map.of("POINTS", "3")).build());

        assertTrue(both.isApplied());
        assertEquals("7", text("SELECT value FROM clan_properties WHERE clan = 1 AND property = 'NO_DOMINANCE_COOLDOWN'"));
        assertEquals("8", text("SELECT value FROM clan_properties WHERE clan = 1 AND property = 'POINTS'"));
        assertFalse(send(server, ClanMutation.builder().op(ClanOp.PROPERTIES).clan(1L).build()).isApplied());
    }

    @Test
    void theChangeSequenceCarriesOnAfterTheServiceRestarts() throws Exception {
        final Connection server = server();
        final ClanReply before = send(server, create(1L, "Alpha", UUID.randomUUID()));
        assertTrue(before.isApplied());

        service.stop();
        service = new ClanService(serviceConnection, new ClanStore(dataSource), PREFIX);
        service.start();
        serviceConnection.flush(Duration.ofSeconds(2));
        final ClanReply after = send(server, create(2L, "Bravo", UUID.randomUUID()));
        final ClanReply refused = send(server, create(3L, "Bravo", UUID.randomUUID()));

        assertEquals(before.getSequence() + 1, after.getSequence(), "A restart does not start the count again");
        assertFalse(refused.isApplied());
        assertEquals(before.getSequence() + 2, send(server, create(3L, "Charlie", UUID.randomUUID())).getSequence(),
                "A refused change takes no number, so it never looks like a missed one");
    }

    @Test
    void aPillageEndsTheEnmityAndStartsOnceUntilItFinishes() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.ENEMY).clan(1L).other(2L).build()).isApplied());
        final long finish = System.currentTimeMillis() + 600_000;

        assertTrue(send(server, pillage(1L, 2L, Long.toString(finish))).isApplied());
        assertFalse(send(server(), pillage(1L, 2L, Long.toString(finish))).isApplied(),
                "A second server asking to start the same pillage is refused");

        assertEquals(0, count("SELECT COUNT(*) FROM clan_enemies WHERE clan IN (1, 2)"));
        assertEquals(finish, count("SELECT finish_at FROM clan_pillages WHERE pillager = 1 AND pillaged = 2"));
        assertFalse(send(server, pillage(1L, 2L, "later")).isApplied());
        assertFalse(send(server, pillage(1L, 9L, Long.toString(finish))).isApplied(), "There is no clan 9");
    }

    @Test
    void aFinishedPillageMakesWayForTheNext() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertTrue(send(server, pillage(1L, 2L, Long.toString(System.currentTimeMillis() - 1))).isApplied());

        assertTrue(send(server, pillage(1L, 2L, Long.toString(System.currentTimeMillis() + 600_000))).isApplied());

        assertEquals(1, count("SELECT COUNT(*) FROM clan_pillages"));
    }

    @Test
    void twoPromotionsFromTheSameRankRaiseItOnce() {
        final Connection server = server();
        final UUID recruit = UUID.randomUUID();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, member(ClanOp.MEMBER_ADD, 1L, recruit, "RECRUIT")).isApplied());

        // Two admins on two servers both saw a recruit
        assertTrue(send(server, member(ClanOp.MEMBER_PROMOTE, 1L, recruit, "RECRUIT")).isApplied());
        assertFalse(send(server(), member(ClanOp.MEMBER_PROMOTE, 1L, recruit, "RECRUIT")).isApplied(),
                "The second promotion was meant for a recruit, who is a member by now");

        assertEquals("MEMBER", text("SELECT rank FROM clan_members WHERE member = '" + recruit + "'"));
        assertFalse(send(server, member(ClanOp.MEMBER_DEMOTE, 1L, recruit, "ADMIN")).isApplied());
        assertTrue(send(server, member(ClanOp.MEMBER_DEMOTE, 1L, recruit, "MEMBER")).isApplied());
        assertEquals("RECRUIT", text("SELECT rank FROM clan_members WHERE member = '" + recruit + "'"));
    }

    @Test
    void leadershipPassesInOneChangeAndOnlyFromTheLeader() {
        final Connection server = server();
        final UUID leader = UUID.randomUUID();
        final UUID heir = UUID.randomUUID();
        final UUID other = UUID.randomUUID();
        assertTrue(send(server, create(1L, "Alpha", leader)).isApplied());
        assertTrue(send(server, member(ClanOp.MEMBER_ADD, 1L, heir, "ADMIN")).isApplied());
        assertTrue(send(server, member(ClanOp.MEMBER_ADD, 1L, other, "ADMIN")).isApplied());

        assertTrue(send(server, transfer(1L, heir, leader)).isApplied());
        assertFalse(send(server(), transfer(1L, other, leader)).isApplied(),
                "A second transfer from the same leader finds them no longer leading");

        assertEquals("ADMIN", text("SELECT rank FROM clan_members WHERE member = '" + leader + "'"));
        assertEquals("LEADER", text("SELECT rank FROM clan_members WHERE member = '" + heir + "'"));
        assertEquals("ADMIN", text("SELECT rank FROM clan_members WHERE member = '" + other + "'"));
        assertEquals(1, count("SELECT COUNT(*) FROM clan_members WHERE rank = 'LEADER'"));
        assertFalse(send(server, transfer(1L, UUID.randomUUID(), heir)).isApplied(), "Only a member can lead");
        assertFalse(send(server, ClanMutation.builder().op(ClanOp.LEADER_TRANSFER).clan(1L).member(other)
                .value("nobody").build()).isApplied());
    }

    @Test
    void twoWritersAtOnceNeverGiveAChunkTwoOwnersOrAPlayerTwoClans() throws Exception {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        // Two stores, as two service pods left running side by side would have
        final ClanStore first = new ClanStore(dataSource);
        final ClanStore second = new ClanStore(dataSource);

        for (int round = 0; round < 40; round++) {
            final String chunk = "world/" + round + "/7";
            final UUID player = UUID.randomUUID();
            race(() -> first.apply(ClanMutation.builder().op(ClanOp.CLAIM).clan(1L).value(chunk).build()),
                    () -> second.apply(ClanMutation.builder().op(ClanOp.CLAIM).clan(2L).value(chunk).build()));
            race(() -> first.apply(member(ClanOp.MEMBER_ADD, 1L, player, "RECRUIT")),
                    () -> second.apply(member(ClanOp.MEMBER_ADD, 2L, player, "RECRUIT")));

            assertEquals(1, count("SELECT COUNT(*) FROM clan_territory WHERE chunk = '" + chunk + "'"), chunk);
            assertEquals(1, count("SELECT COUNT(*) FROM clan_members WHERE member = '" + player + "'"),
                    player.toString());
        }
    }

    /** Runs both at the same moment and waits for both, a refusal included. */
    private static void race(StoreCall one, StoreCall other) throws Exception {
        final CyclicBarrier start = new CyclicBarrier(2);
        final ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            final var a = threads.submit(() -> attempt(start, one));
            final var b = threads.submit(() -> attempt(start, other));
            a.get();
            b.get();
        } finally {
            threads.shutdown();
        }
    }

    private static Void attempt(CyclicBarrier start, StoreCall call) throws Exception {
        start.await();
        try {
            call.run();
        } catch (ClanRefusal | SQLException refused) {
            // The loser of the race is refused, which is the point
        }
        return null;
    }

    @FunctionalInterface
    private interface StoreCall {
        void run() throws Exception;
    }

    @Test
    void aKillMovesDominanceFromWhatIsStored() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.ENEMY).clan(1L).other(2L).build()).isApplied());
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.DOMINANCE).clan(2L).other(1L).value("10").build())
                .isApplied());

        // Alpha kills while Bravo leads, so only the lead shrinks
        assertTrue(send(server, kill(1L, 2L, "6")).isApplied());
        assertEquals(0, count("SELECT dominance FROM clan_enemies WHERE clan = 1 AND enemy_clan = 2"));
        assertEquals(4, count("SELECT dominance FROM clan_enemies WHERE clan = 2 AND enemy_clan = 1"));

        // Once the lead is gone Alpha gains, never past 100
        assertTrue(send(server, kill(1L, 2L, "6")).isApplied());
        assertTrue(send(server, kill(1L, 2L, "6")).isApplied());
        assertEquals(6, count("SELECT dominance FROM clan_enemies WHERE clan = 1 AND enemy_clan = 2"));
        assertEquals(0, count("SELECT dominance FROM clan_enemies WHERE clan = 2 AND enemy_clan = 1"));
        assertTrue(send(server, kill(1L, 2L, "200")).isApplied());
        assertEquals(100, count("SELECT dominance FROM clan_enemies WHERE clan = 1 AND enemy_clan = 2"));

        assertFalse(send(server, kill(1L, 3L, "6")).isApplied(), "A kill on a clan that is not an enemy moved dominance");
    }

    private static ClanMutation kill(long killer, long killed, String amount) {
        return ClanMutation.builder().op(ClanOp.DOMINANCE_KILL).clan(killer).other(killed).value(amount).build();
    }

    @Test
    void aPlayerJoinedToTwoClansFromTwoServersEndsUpInOne() throws Exception {
        final Connection first = server();
        final Connection second = server();
        final UUID player = UUID.randomUUID();
        assertTrue(send(first, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(first, create(2L, "Bravo", UUID.randomUUID())).isApplied());

        final CompletableFuture<ClanReply> joinFirst = CompletableFuture.supplyAsync(
                () -> send(first, member(ClanOp.MEMBER_ADD, 1L, player, "RECRUIT")));
        final CompletableFuture<ClanReply> joinSecond = CompletableFuture.supplyAsync(
                () -> send(second, member(ClanOp.MEMBER_ADD, 2L, player, "RECRUIT")));

        assertTrue(joinFirst.get(5, TimeUnit.SECONDS).isApplied() ^ joinSecond.get(5, TimeUnit.SECONDS).isApplied());
        assertEquals(1, count("SELECT COUNT(*) FROM clan_members WHERE member = '" + player + "'"));
    }

    @Test
    void aTakenNameIsRefused() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());

        final ClanReply reply = send(server, create(2L, "alpha", UUID.randomUUID()));

        assertFalse(reply.isApplied());
        assertEquals(0, count("SELECT COUNT(*) FROM clans WHERE id = 2"));
    }

    @Test
    void disbandingRemovesTheClanAndItsRelations() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.ENEMY).clan(1L).other(2L).build()).isApplied());
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.CAMP_PERMISSION).clan(1L).scope("ALLY_CONTAINERS")
                .flag(true).build()).isApplied());

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.DISBAND).clan(1L).build()).isApplied());

        assertEquals(0, count("SELECT COUNT(*) FROM clans WHERE id = 1"));
        assertEquals(0, count("SELECT COUNT(*) FROM clan_enemies"));
        assertEquals(0, count("SELECT COUNT(*) FROM clan_camp_permissions"));
    }

    @Test
    void aPlayersClanIsTheOneInTheRealmsNewestSeason() {
        final Connection server = server();
        final UUID lastSeason = UUID.randomUUID();
        final UUID thisSeason = UUID.randomUUID();
        final UUID otherRealm = UUID.randomUUID();
        assertTrue(send(server, create(1L, "Alpha", lastSeason, 1)).isApplied());
        assertTrue(send(server, create(2L, "Bravo", thisSeason, 2)).isApplied());
        assertTrue(send(server, create(3L, "Charlie", otherRealm, 3)).isApplied());

        assertEquals(Optional.of("2"), clanOf(server, thisSeason));
        assertEquals(Optional.empty(), clanOf(server, lastSeason));
        assertEquals(Optional.empty(), clanOf(server, otherRealm));
        assertEquals(Optional.empty(), clanOf(server, UUID.randomUUID()));
    }

    @Test
    void aRenameAndARemovedMemberAreStoredAndAMissingClanIsRefused() {
        final Connection server = server();
        final UUID member = UUID.randomUUID();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, member(ClanOp.MEMBER_ADD, 1L, member, "RECRUIT")).isApplied());

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.RENAME).clan(1L).name("Bravo").build()).isApplied());
        assertTrue(send(server, member(ClanOp.MEMBER_REMOVE, 1L, member, null)).isApplied());

        assertEquals("Bravo", text("SELECT name FROM clans WHERE id = 1"));
        assertEquals(0, count("SELECT COUNT(*) FROM clan_members WHERE member = '" + member + "'"));
        final ClanReply missing = send(server, ClanMutation.builder().op(ClanOp.RENAME).clan(9L).name("Ghost").build());
        assertFalse(missing.isApplied());
        assertEquals("No clan 9", missing.getError());
    }

    @Test
    void aMutationWithoutTheFieldItsOpNeedsChangesNothing() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());

        final ClanReply reply = send(server, ClanMutation.builder().op(ClanOp.RENAME).clan(1L).build());

        assertFalse(reply.isApplied());
        assertEquals("The mutation is missing a field its op needs", reply.getError());
        assertEquals("Alpha", text("SELECT name FROM clans WHERE id = 1"));
    }

    @Test
    void onlyAlliesCanBeTrustedAndBothSidesChangeTogether() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertFalse(send(server, trust(1L, 2L, true)).isApplied(), "Clans that are not allied cannot trust");

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.ALLY).clan(1L).other(2L).build()).isApplied());
        assertTrue(send(server, trust(1L, 2L, true)).isApplied());
        assertEquals(2, count("SELECT COUNT(*) FROM clan_alliances WHERE trusted = 1"));

        assertTrue(send(server, trust(2L, 1L, false)).isApplied());
        assertEquals(2, count("SELECT COUNT(*) FROM clan_alliances WHERE trusted = 0"));

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.UNALLY).clan(2L).other(1L).build()).isApplied());
        assertEquals(0, count("SELECT COUNT(*) FROM clan_alliances"));
        assertFalse(send(server, trust(1L, 2L, true)).isApplied());
    }

    @Test
    void endingAnEnmityRemovesItFromBothSides() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.ENEMY).clan(1L).other(2L).build()).isApplied());
        assertEquals(2, count("SELECT COUNT(*) FROM clan_enemies"));

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.UNENEMY).clan(2L).other(1L).build()).isApplied());

        assertEquals(0, count("SELECT COUNT(*) FROM clan_enemies"));
    }

    @Test
    void theCoreAndMailboxAreStoredAndAMovedCoreCanBeCleared() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.CORE).clan(1L).value("world/1/64/2").build()).isApplied());
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.MAILBOX).clan(1L).value("letters").build()).isApplied());
        assertEquals("world/1/64/2", text("SELECT home FROM clans WHERE id = 1"));
        assertEquals("letters", text("SELECT mailbox FROM clan_metadata WHERE clan = 1"));

        assertTrue(send(server, ClanMutation.builder().op(ClanOp.CORE).clan(1L).build()).isApplied());
        assertEquals("", text("SELECT home FROM clans WHERE id = 1"));
    }

    @Test
    void dominanceThatIsNotANumberIsRefusedAndChangesNothing() {
        final Connection server = server();
        assertTrue(send(server, create(1L, "Alpha", UUID.randomUUID())).isApplied());
        assertTrue(send(server, create(2L, "Bravo", UUID.randomUUID())).isApplied());
        assertTrue(send(server, ClanMutation.builder().op(ClanOp.ENEMY).clan(1L).other(2L).build()).isApplied());

        final ClanReply set = send(server, ClanMutation.builder().op(ClanOp.DOMINANCE).clan(1L).other(2L).value("lots")
                .build());
        final ClanReply kill = send(server, ClanMutation.builder().op(ClanOp.DOMINANCE_KILL).clan(1L).other(2L)
                .value("lots").build());

        assertEquals("Dominance lots is not a number", set.getError());
        assertEquals("Dominance lots is not a number", kill.getError());
        assertEquals(0, count("SELECT SUM(dominance) FROM clan_enemies"));
    }

    private static ClanMutation trust(long clan, long other, boolean trusted) {
        return ClanMutation.builder().op(ClanOp.TRUST).clan(clan).other(other).flag(trusted).build();
    }

    private CompletableFuture<List<ClanReply>> editConcurrently(Connection server, long clan, UUID shared, int count,
                                                                CountDownLatch start) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                start.await();
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
            final List<ClanReply> replies = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                replies.add(send(server, member(ClanOp.MEMBER_ADD, clan, UUID.randomUUID(), "RECRUIT")));
            }
            replies.add(send(server, member(ClanOp.MEMBER_PROMOTE, clan, shared, null)));
            return replies;
        });
    }

    /** Sends {@code mutation} from {@code first} and waits for {@code second} to see it announced and stored. */
    private void assertShowsWithinASecond(Connection first, Connection second, ClanMutation mutation, String stored,
                                          String expected) throws Exception {
        final CountDownLatch seen = new CountDownLatch(1);
        final AtomicLong seenAfter = new AtomicLong();
        final long[] sentAt = new long[1];
        final Dispatcher dispatcher = second.createDispatcher(message -> {
            final ClanChange change = change(message);
            if (change.getOp() == mutation.getOp() && change.getClans().contains(mutation.getClan())
                    && expected.equals(text(stored))) {
                seenAfter.set(System.nanoTime() - sentAt[0]);
                seen.countDown();
            }
        });
        dispatcher.subscribe(Subjects.bus(PREFIX, ClanTopics.CHANGED));
        second.flush(Duration.ofSeconds(2));

        sentAt[0] = System.nanoTime();
        assertTrue(send(first, mutation).isApplied());

        assertTrue(seen.await(1, TimeUnit.SECONDS), "The other server read the " + mutation.getOp() + " within a second");
        assertTrue(Duration.ofNanos(seenAfter.get()).compareTo(Duration.ofSeconds(1)) < 0);
        second.closeDispatcher(dispatcher);
    }

    private static ClanMutation create(long clan, String name, UUID leader) {
        return create(clan, name, leader, 1);
    }

    private static ClanMutation create(long clan, String name, UUID leader, int realm) {
        return ClanMutation.builder().op(ClanOp.CREATE).clan(clan).name(name).realm(realm).member(leader).build();
    }

    private static Optional<String> clanOf(Connection server, UUID player) {
        final NetworkEnvelope request = new NetworkEnvelope(ClanTopics.MEMBERSHIP, "test", UUID.randomUUID().toString(),
                false, Map.of(ClanMembership.PLAYER, player.toString(), ClanMembership.REALM, "network"));
        try {
            final Message reply = server.request(Subjects.bus(PREFIX, ClanTopics.MEMBERSHIP), CODEC.encode(request),
                    Duration.ofSeconds(5));
            if (reply == null) {
                throw new IllegalStateException("The service did not answer the membership question");
            }
            return Optional.ofNullable(CODEC.decode(reply.getData()).getPayload().get(ClanMembership.CLAN));
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    private static ClanMutation add(long clan, Map<String, String> amounts) {
        return ClanMutation.builder().op(ClanOp.PROPERTIES_ADD).clan(clan).properties(amounts).build();
    }

    private static ClanMutation drain(String period, Long... clans) {
        return ClanMutation.builder().op(ClanOp.ENERGY_DRAIN).clans(List.of(clans)).value(period).build();
    }

    private static ClanMutation pillage(long pillager, long pillaged, String finish) {
        return ClanMutation.builder().op(ClanOp.PILLAGE).clan(pillager).other(pillaged).value(finish).build();
    }

    private static ClanMutation transfer(long clan, UUID heir, UUID leader) {
        return ClanMutation.builder().op(ClanOp.LEADER_TRANSFER).clan(clan).member(heir).value(leader.toString())
                .build();
    }

    private static ClanMutation member(ClanOp op, long clan, UUID member, String rank) {
        return ClanMutation.builder().op(op).clan(clan).member(member).rank(rank).build();
    }

    private static ClanReply send(Connection server, ClanMutation mutation) {
        final NetworkEnvelope request = new NetworkEnvelope(ClanTopics.MUTATE, "test", UUID.randomUUID().toString(),
                false, mutation.toPayload());
        try {
            final Message reply = server.request(Subjects.bus(PREFIX, ClanTopics.MUTATE), CODEC.encode(request),
                    Duration.ofSeconds(5));
            if (reply == null) {
                throw new IllegalStateException("The service did not answer " + mutation.getOp());
            }
            return ClanReply.fromPayload(CODEC.decode(reply.getData()).getPayload());
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    private static ClanChange change(Message message) {
        try {
            return ClanChange.fromPayload(CODEC.decode(message.getData()).getPayload());
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private Connection server() {
        try {
            final Connection connection = connect();
            servers.add(connection);
            return connection;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    private static Connection connect() throws IOException, InterruptedException {
        return Nats.connect("nats://" + NATS.getHost() + ":" + NATS.getMappedPort(4222));
    }

    private static void awaitSize(List<?> list, int size) throws InterruptedException {
        final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (list.size() < size && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        assertEquals(size, list.size());
    }

    private static long count(String sql) {
        return Long.parseLong(text(sql));
    }

    private static String text(String sql) {
        try (java.sql.Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getString(1);
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** The clan tables as the plugin's migrations create them, so the test schema cannot drift from the real one. */
    private static List<String> clanTableDefinitions() throws IOException {
        final Pattern create = Pattern.compile("^(?:CREATE TABLE IF NOT EXISTS (\\w+)\\s*\\(.*?\\);"
                + "|(?:ALTER TABLE|UPDATE|DELETE FROM) (\\w+)\\b[^;]*;"
                + "|CREATE UNIQUE INDEX IF NOT EXISTS \\w+ ON (\\w+)\\b[^;]*;)", Pattern.DOTALL | Pattern.MULTILINE);
        final List<String> definitions = new ArrayList<>();
        try (var files = Files.list(MIGRATIONS)) {
            for (Path file : files.sorted().toList()) {
                final Matcher matcher = create.matcher(Files.readString(file));
                while (matcher.find()) {
                    if (CLAN_TABLES.contains(tableOf(matcher))) {
                        definitions.add(matcher.group());
                    }
                }
            }
        }
        return definitions;
    }

    /** The clan table a migration statement creates, alters or writes, as the statement pattern captured it. */
    private static String tableOf(Matcher matcher) {
        for (int group = 1; group <= matcher.groupCount(); group++) {
            if (matcher.group(group) != null) {
                return matcher.group(group);
            }
        }
        return "";
    }
}
