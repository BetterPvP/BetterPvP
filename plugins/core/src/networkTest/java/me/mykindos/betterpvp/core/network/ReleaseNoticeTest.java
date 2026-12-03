package me.mykindos.betterpvp.core.network;

import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.LabelLeases;
import me.mykindos.betterpvp.core.framework.net.NatsLabelLeases;
import me.mykindos.betterpvp.core.framework.net.NatsMessageBus;
import me.mykindos.betterpvp.core.framework.release.DatabaseReleaseMarkers;
import me.mykindos.betterpvp.core.framework.release.ReleaseWatch;
import me.mykindos.betterpvp.network.protocol.DirectoryKeys;
import me.mykindos.betterpvp.network.protocol.ReleaseMessages;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.sql.Connection;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Releases written straight to Postgres, the way the admin console and the pack server write them, reach the other
 * servers as notices on NATS, from whichever one server holds the watch.
 */
@DisplayName("Release notices")
class ReleaseNoticeTest {

    private static Network network;

    @BeforeAll
    static void start() throws Exception {
        MockBukkit.mock();
        network = new Network();
        sql("CREATE TABLE IF NOT EXISTS content (id serial PRIMARY KEY, published jsonb, published_at timestamptz)");
        for (String table : List.of("purity_distributions", "purity_reforge_bias", "purity_rune_slot_distributions")) {
            sql("CREATE TABLE IF NOT EXISTS " + table + " (name text PRIMARY KEY, published jsonb, published_at timestamptz)");
        }
        sql("CREATE TABLE IF NOT EXISTS resource_pack_release (id bigserial PRIMARY KEY, channel text NOT NULL,"
                + " manifest jsonb NOT NULL)");
    }

    @AfterAll
    static void stop() throws Exception {
        if (network != null) {
            network.close();
        }
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("reach other servers from one watcher, and from the next one when it goes")
    void releasesReachEveryServer() throws Exception {
        final List<BusMessage> heard = new CopyOnWriteArrayList<>();
        final NatsMessageBus listener = bus("clans-1");
        listener.subscribe(ReleaseMessages.CONTENT, heard::add);
        listener.subscribe(ReleaseMessages.PACK, heard::add);

        final ScheduledExecutorService ticks = Executors.newScheduledThreadPool(2);
        final Map<String, ScheduledFuture<?>> watching = new HashMap<>();
        for (String server : List.of("hub-1", "hub-2")) {
            final ReleaseWatch watch = watch(server);
            watching.put(server, ticks.scheduleAtFixedRate(watch::watch, 0, 200, TimeUnit.MILLISECONDS));
        }

        try {
            Network.await("the first content notice", () -> !of(heard, ReleaseMessages.CONTENT).isEmpty());
            final String watcher = of(heard, ReleaseMessages.CONTENT).get(0).getOrigin();

            sql("INSERT INTO resource_pack_release (channel, manifest) VALUES ('staging', '{}')");
            Network.await("the pack notice", () -> of(heard, ReleaseMessages.PACK).stream()
                    .anyMatch(notice -> "staging".equals(notice.getOrDefault(ReleaseMessages.CHANNEL, ""))));

            sql("INSERT INTO content (published, published_at) VALUES ('{}', now())");
            Network.await("the content notice to move", () -> of(heard, ReleaseMessages.CONTENT).stream()
                    .map(notice -> notice.getOrDefault(ReleaseMessages.MARKER, ""))
                    .distinct().count() == 2);

            assertEquals(1, heard.stream().map(BusMessage::getOrigin).distinct().count(),
                    "only the server holding the watch announces");

            // The holder stops, as a crash would, and the other takes over once the lease runs out
            watching.get(watcher).cancel(false);
            final String next = "hub-1".equals(watcher) ? "hub-2" : "hub-1";
            sql("INSERT INTO resource_pack_release (channel, manifest) VALUES ('staging', '{}')");
            Network.await("the next watcher to announce the new release", () -> of(heard, ReleaseMessages.PACK).stream()
                    .anyMatch(notice -> next.equals(notice.getOrigin())));
        } finally {
            ticks.shutdownNow();
        }
    }

    private static List<BusMessage> of(List<BusMessage> heard, String topic) {
        return heard.stream().filter(notice -> topic.equals(notice.getTopic())).toList();
    }

    private static NatsMessageBus bus(String name) throws Exception {
        final NatsMessageBus bus = new NatsMessageBus(network.connect(name), network.getPrefix(), () -> name);
        bus.start();
        return bus;
    }

    private static ReleaseWatch watch(String name) throws Exception {
        final LabelLeases duties = NatsLabelLeases.open(network.connect(name), DirectoryKeys.duties(network.getPrefix()),
                1, Network.LEASE);
        final DatabaseReleaseMarkers markers = new DatabaseReleaseMarkers(
                () -> DSL.using(network.getDataSource(), SQLDialect.POSTGRES));
        return new ReleaseWatch(bus(name), () -> duties, markers, () -> name, System::currentTimeMillis);
    }

    private static void sql(String statement) throws Exception {
        try (Connection connection = network.getDataSource().getConnection(); Statement sql = connection.createStatement()) {
            sql.execute(statement);
        }
    }
}
