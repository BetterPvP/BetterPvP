package me.mykindos.betterpvp.core.resourcepack;

import com.sun.net.httpserver.HttpServer;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.network.protocol.ReleaseMessages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.resource.ResourcePackStatus;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Resource packs")
class ResourcePacksTest {

    private static final ReleasedPack CORE = pack("core", "aaa");
    private static final ReleasedPack ITEMS = pack("items", "bbb");

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Nested
    @DisplayName("the current release")
    class Service {

        private final PackReleaseStore database = mock(PackReleaseStore.class);
        private final PackServerReleaseStore packServer = mock(PackServerReleaseStore.class);
        // A Core that isn't enabled runs its tasks straight away
        private final ResourcePackService service = new ResourcePackService(mock(Core.class), database, packServer,
                FixedConfig.of(new ResourcePackConfig("https://packs.test", true, "staging")));

        @Test
        @DisplayName("comes from the database first, and announcing it tells listeners the old and new release")
        void fromTheDatabase() {
            final PackRelease release = release("2", CORE);
            when(database.latest("staging")).thenReturn(Optional.of(release));

            service.reload();

            assertSame(release, service.current().orElseThrow());
            final List<PackReleaseChangedEvent> changes = changes();
            assertEquals(1, changes.size());
            assertEquals(null, changes.getFirst().getPrevious());
            assertSame(release, changes.getFirst().getCurrent());
            verify(packServer, never()).latest(anyString());
        }

        @Test
        @DisplayName("falls back to the pack server, and a reload of the same version announces nothing")
        void fromThePackServer() {
            when(database.latest("staging")).thenReturn(Optional.empty());
            when(packServer.latest("staging")).thenReturn(Optional.of(release("3", CORE)));

            service.reload();
            service.reload();

            assertEquals("3", service.current().orElseThrow().getVersion());
            assertEquals(1, changes().size());
            assertEquals("staging", service.getChannel());
        }

        @Test
        @DisplayName("with no release anywhere, or a store that fails, nothing is served")
        void nothing() {
            when(database.latest("staging")).thenReturn(Optional.empty());
            when(packServer.latest("staging")).thenReturn(Optional.empty());
            service.reload();

            when(database.latest("staging")).thenThrow(new IllegalStateException("down"));
            service.reload();

            assertTrue(service.current().isEmpty());
            assertTrue(changes().isEmpty());
        }

        private List<PackReleaseChangedEvent> changes() {
            return server.getPluginManager().getFiredEvents()
                    .filter(PackReleaseChangedEvent.class::isInstance).map(PackReleaseChangedEvent.class::cast).toList();
        }
    }

    @Nested
    @DisplayName("sending packs")
    class Sending {

        private final ResourcePackService service = mock(ResourcePackService.class);
        private final ResourcePackListener listener = new ResourcePackListener(service,
                FixedConfig.of(new ResourcePackConfig("https://packs.test", true, "staging")));

        @Test
        @DisplayName("a joining player who loads every pack is let in")
        void loads() {
            when(service.current()).thenReturn(Optional.of(release("1", CORE, ITEMS)));
            final Joining joining = new Joining(ResourcePackStatus.SUCCESSFULLY_LOADED);

            listener.onConfigure(joining.event);

            verify(joining.connection, never()).disconnect(any());
            assertEquals(2, joining.sent.getFirst().packs().size());
            assertTrue(joining.sent.getFirst().required());
        }

        @Test
        @DisplayName("a joining player who declines or fails a pack is disconnected and told which")
        void refuses() {
            when(service.current()).thenReturn(Optional.of(release("1", CORE)));

            final Joining declined = new Joining(ResourcePackStatus.DECLINED);
            listener.onConfigure(declined.event);
            final Joining failed = new Joining(ResourcePackStatus.FAILED_DOWNLOAD);
            listener.onConfigure(failed.event);

            assertEquals("core.resourcepack.declined", key(declined.reason()));
            assertEquals("core.resourcepack.failed", key(failed.reason()));
        }

        @Test
        @DisplayName("nothing is sent with packs switched off or no release yet")
        void nothingToSend() {
            when(service.current()).thenReturn(Optional.empty());
            final Joining noRelease = new Joining(ResourcePackStatus.SUCCESSFULLY_LOADED);
            listener.onConfigure(noRelease.event);

            when(service.current()).thenReturn(Optional.of(release("1", CORE)));
            final Joining off = new Joining(ResourcePackStatus.SUCCESSFULLY_LOADED);
            new ResourcePackListener(service, FixedConfig.of(new ResourcePackConfig("x", false, "staging")))
                    .onConfigure(off.event);

            assertTrue(noRelease.sent.isEmpty());
            assertTrue(off.sent.isEmpty());
        }

        @Test
        @DisplayName("a new release sends online players the changed packs and takes away dropped ones")
        void newRelease() {
            final PackSink player = new PackSink(server);
            server.addPlayer(player);
            final ReleasedPack ui = pack("ui", "ddd");

            listener.onReleaseChanged(new PackReleaseChangedEvent(release("1", CORE, ITEMS, pack("old", "eee")),
                    release("2", CORE, sameId(ITEMS, "ccc"), ui)));

            assertEquals(1, player.sent.size());
            assertEquals(List.of(ITEMS.getId(), ui.getId()),
                    player.sent.getFirst().packs().stream().map(info -> info.id()).toList());
            assertEquals(List.of(pack("old", "eee").getId()), player.removed);
        }

        @Test
        @DisplayName("the first release, or a release that changes nothing, sends nothing")
        void quietReleases() {
            final PackSink player = new PackSink(server);
            server.addPlayer(player);

            listener.onReleaseChanged(new PackReleaseChangedEvent(null, release("1", CORE)));
            listener.onReleaseChanged(new PackReleaseChangedEvent(release("1", CORE), release("2", CORE)));

            assertTrue(player.sent.isEmpty());
            assertTrue(player.removed.isEmpty());
        }

        @Test
        @DisplayName("resending gives a player the whole current release again")
        void resend() {
            final PackSink player = new PackSink(server);
            server.addPlayer(player);
            when(service.current()).thenReturn(Optional.of(release("1", CORE, ITEMS)));

            listener.resend(player);

            assertEquals(2, player.sent.getFirst().packs().size());
            assertTrue(player.sent.getFirst().replace());
        }
    }

    @Test
    @DisplayName("glyphs come from the current release, empty when it lacks one")
    void glyphs() {
        new Glyphs().onReleaseChanged(new PackReleaseChangedEvent(null, new PackRelease("1", List.of(),
                Map.of("coin", new ReleasedGlyph("betterpvp:icons", "")), Map.of())));

        final Component coin = Glyphs.glyph("coin");
        assertEquals("", ((TextComponent) coin).content());
        assertEquals("betterpvp:icons", coin.font().asString());
        assertEquals(Component.empty(), Glyphs.glyph("missing"));
        assertEquals(Component.empty(), Glyphs.glyph("missing"));

        new Glyphs().onReleaseChanged(new PackReleaseChangedEvent(null, new PackRelease("2", List.of(), null, Map.of())));
        assertEquals(Component.empty(), Glyphs.glyph("coin"));
        assertTrue(Glyphs.shift(-4).toString().contains("space.-4"));
    }

    @Test
    @DisplayName("a pack release notice for this channel, with a new marker, reloads the packs once")
    void releaseNotices() {
        final MessageBus bus = mock(MessageBus.class);
        final ResourcePackService service = mock(ResourcePackService.class);
        when(service.getChannel()).thenReturn("staging");
        new PackReleaseListener(bus, service).onServerStart(mock(ServerStartEvent.class));
        verify(service).reload();
        @SuppressWarnings("unchecked")
        final ArgumentCaptor<Consumer<BusMessage>> handler = ArgumentCaptor.forClass(Consumer.class);
        verify(bus).subscribe(eq(ReleaseMessages.PACK), handler.capture());

        handler.getValue().accept(notice("staging", "a"));
        handler.getValue().accept(notice("staging", "a"));
        handler.getValue().accept(notice("live", "b"));
        handler.getValue().accept(notice("staging", "c"));

        verify(service, times(3)).reload();
    }

    @Test
    @DisplayName("the database holds the newest release of each channel")
    void databaseStore() {
        final Database database = TestPostgres.create(null, "packs");
        database.getDslContext().execute("insert into resource_pack_release (channel, manifest) values "
                + "('staging', '{\"version\":\"1\",\"packs\":[]}'), "
                + "('staging', '{\"version\":\"2\",\"packs\":[]}'), "
                + "('live', '{\"version\":\"9\",\"packs\":[]}')");
        final DatabasePackReleaseStore store = new DatabasePackReleaseStore(database);

        assertEquals("2", store.latest("staging").orElseThrow().getVersion());
        assertEquals("9", store.latest("live").orElseThrow().getVersion());
        assertTrue(store.latest("nowhere").isEmpty());
    }

    @Test
    @DisplayName("the pack server's manifest for a channel is read, with no release on a 404 and an error otherwise")
    void packServerStore() throws IOException {
        final HttpServer http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/manifest/staging.json", exchange -> {
            final byte[] body = "{\"version\":\"5\",\"packs\":[{\"name\":\"core\",\"url\":\"https://x/core.zip\"}]}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        http.createContext("/manifest/broken.json", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        http.createContext("/manifest/", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        http.start();
        try {
            final PackServerReleaseStore store = new PackServerReleaseStore(FixedConfig.of(new ResourcePackConfig(
                    "http://127.0.0.1:" + http.getAddress().getPort(), true, "staging")));

            final PackRelease release = store.latest("staging").orElseThrow();
            assertEquals("5", release.getVersion());
            assertEquals("core", release.getPacks().getFirst().getName());
            assertTrue(store.latest("missing").isEmpty());
            assertThrows(IllegalStateException.class, () -> store.latest("broken"));
        } finally {
            http.stop(0);
        }
    }

    private static BusMessage notice(String channel, String marker) {
        return BusMessage.of(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, channel, ReleaseMessages.MARKER, marker));
    }

    private static String key(Component component) {
        return ((TranslatableComponent) component).key();
    }

    private static PackRelease release(String version, ReleasedPack... packs) {
        return new PackRelease(version, List.of(packs), Map.of(), Map.of());
    }

    private static ReleasedPack pack(String name, String sha1) {
        return new ReleasedPack(name, UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)),
                "https://packs.test/" + name + ".zip", sha1, 10);
    }

    private static ReleasedPack sameId(ReleasedPack pack, String sha1) {
        return new ReleasedPack(pack.getName(), pack.getId(), pack.getUrl(), sha1, pack.getSize());
    }

    /** A player at the configuration stage whose client answers every pack with one status. */
    private static final class Joining {

        private final AsyncPlayerConnectionConfigureEvent event = mock(AsyncPlayerConnectionConfigureEvent.class);
        private final PlayerConfigurationConnection connection = mock(PlayerConfigurationConnection.class);
        private final List<ResourcePackRequest> sent = new ArrayList<>();

        Joining(ResourcePackStatus answer) {
            final Audience audience = mock(Audience.class);
            when(event.getConnection()).thenReturn(connection);
            when(connection.getAudience()).thenReturn(audience);
            doAnswer(invocation -> {
                final ResourcePackRequest request = invocation.getArgument(0);
                sent.add(request);
                request.packs().forEach(info -> request.callback().packEventReceived(info.id(), answer, audience));
                return null;
            }).when(audience).sendResourcePacks(any(ResourcePackRequest.class));
        }

        Component reason() {
            final ArgumentCaptor<Component> reason = ArgumentCaptor.forClass(Component.class);
            verify(connection).disconnect(reason.capture());
            return reason.getValue();
        }
    }

    /** A player that keeps the pack requests it's sent and the packs taken from it. */
    private static final class PackSink extends PlayerMock {

        private final List<ResourcePackRequest> sent = new ArrayList<>();
        private final List<UUID> removed = new ArrayList<>();

        PackSink(ServerMock server) {
            super(server, "Packed");
        }

        @Override
        public void sendResourcePacks(ResourcePackRequest request) {
            sent.add(request);
        }

        @Override
        public void removeResourcePacks(UUID id, UUID... others) {
            removed.add(id);
            removed.addAll(List.of(others));
        }
    }
}
