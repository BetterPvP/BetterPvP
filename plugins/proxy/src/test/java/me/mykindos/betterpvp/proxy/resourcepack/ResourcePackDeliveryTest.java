package me.mykindos.betterpvp.proxy.resourcepack;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.velocitypowered.api.event.Continuation;
import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.PlayerResourcePackStatusEvent;
import com.velocitypowered.api.event.player.PlayerSettingsChangedEvent;
import com.velocitypowered.api.event.player.configuration.PlayerConfigurationEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.player.PlayerSettings;
import me.mykindos.betterpvp.network.protocol.ReleaseMessages;
import me.mykindos.betterpvp.proxy.ProxyConfig;
import me.mykindos.betterpvp.proxy.network.ProxyBus;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Which release the proxy holds, and which packs it sends, takes away or kicks a player over. */
class ResourcePackDeliveryTest {

    private static final UUID CORE = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    private static final UUID ICONS = UUID.fromString("00000000-0000-0000-0000-00000000000e");
    private static final UUID MUSIC = UUID.fromString("00000000-0000-0000-0000-00000000000f");

    @TempDir
    Path dataDirectory;

    private final Logger logger = mock(Logger.class);
    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    // The feed

    @Test
    void aNoticeForThisChannelWithANewMarkerReadsTheReleaseAndAnnouncesANewVersion() throws Exception {
        final List<String> changes = new ArrayList<>();
        final List<Optional<PackRelease>> releases = new ArrayList<>(List.of(
                Optional.of(release("v1", pack(CORE, "a"))), Optional.of(release("v1", pack(CORE, "a"))),
                Optional.of(release("v2", pack(CORE, "b")))));
        final PackReleaseFeed feed = new PackReleaseFeed(config("database_url = \"\""), logger,
                channel -> releases.removeFirst(),
                (previous, current) -> changes.add((previous == null ? "none" : previous.getVersion()) + ">"
                        + current.getVersion()));
        final BiConsumer<String, Map<String, String>> notices = listen(feed);

        notices.accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "staging", ReleaseMessages.MARKER, "1"));
        notices.accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "staging", ReleaseMessages.MARKER, "1"));
        notices.accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "production", ReleaseMessages.MARKER, "2"));
        notices.accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "staging", ReleaseMessages.MARKER, "2"));
        notices.accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "staging", ReleaseMessages.MARKER, "3"));

        assertEquals(List.of("none>v1", "v1>v2"), changes, "a repeated notice and the same version change nothing");
        assertEquals("v2", feed.current().orElseThrow().getVersion());
    }

    @Test
    void aChannelWithNoReleaseKeepsWhatTheProxyHad() throws Exception {
        final PackReleaseFeed feed = new PackReleaseFeed(config("database_url = \"\""), logger,
                channel -> Optional.empty(), (previous, current) -> {
        });

        listen(feed).accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "staging", ReleaseMessages.MARKER, "1"));

        assertTrue(feed.current().isEmpty());
        verify(logger).warn(anyString(), eq("staging"));
    }

    @Test
    void aDatabaseThatIsNotPostgresOrAFailingPackServerIsOnlyLogged() throws Exception {
        final PackReleaseFeed notPostgres = new PackReleaseFeed(config("database_url = \"jdbc:mysql://db/packs\""),
                logger, channel -> Optional.empty(), (previous, current) -> {
        });
        final PackReleaseFeed down = new PackReleaseFeed(config("database_url = \"\""), logger,
                channel -> {
                    throw new IOException("connection refused");
                }, (previous, current) -> {
        });

        listen(notPostgres).accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "staging",
                ReleaseMessages.MARKER, "1"));
        listen(down).accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "staging", ReleaseMessages.MARKER, "1"));

        assertTrue(notPostgres.current().isEmpty());
        assertTrue(down.current().isEmpty());
        verify(logger, times(2)).warn(anyString(), eq("staging"), any(Exception.class));
    }

    @Test
    void anInterruptedReadKeepsTheInterrupt() throws Exception {
        final PackReleaseFeed feed = new PackReleaseFeed(config("database_url = \"\""), logger,
                channel -> {
                    throw new InterruptedException();
                }, (previous, current) -> {
        });
        try {
            listen(feed).accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "staging",
                    ReleaseMessages.MARKER, "1"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    // The pack server's manifest

    @Test
    void thePackServersManifestIsTheReleaseAndAMissingOneIsNone() throws Exception {
        final String url = serve(Map.of(
                "/manifest/staging.json", "200 " + new ObjectMapper().writeValueAsString(Map.of("version", "v7")),
                "/manifest/empty.json", "404 ",
                "/manifest/broken.json", "500 "));
        final PackServerReleaseStore store = new PackServerReleaseStore(url);

        assertEquals("v7", store.latest("staging").orElseThrow().getVersion());
        assertTrue(store.latest("empty").isEmpty());
        assertEquals("Pack server answered 500 for channel broken",
                assertThrows(IOException.class, () -> store.latest("broken")).getMessage());
    }

    // Sending packs

    @Test
    void aPlayerGetsEveryPackOnceWhenTheyFirstConfigure() throws Exception {
        final ResourcePackSender sender = sender(release("v1", pack(CORE, "a"), pack(ICONS, "b")));
        final Player player = player();

        sender.onConfiguration(configured(player));
        sender.onConfiguration(configured(player));

        final ResourcePackRequest request = sentRequest(player);
        assertTrue(request.replace());
        assertTrue(request.required());
        assertEquals(List.of(CORE, ICONS), request.packs().stream().map(ResourcePackInfo::id).toList());

        sender.onDisconnect(disconnected(player));
        sender.onConfiguration(configured(player));
        verify(player, times(2)).sendResourcePacks(any(ResourcePackRequest.class));
    }

    @Test
    void withoutAReleaseNoPacksAreSent() throws Exception {
        final PackReleaseFeed empty = new PackReleaseFeed(config("database_url = \"\""), logger,
                channel -> Optional.empty(), (previous, current) -> {
        });
        final Player player = player();

        new ResourcePackSender(mock(ProxyServer.class), logger, empty).onConfiguration(configured(player));

        verify(player, never()).sendResourcePacks(any(ResourcePackRequest.class));
    }

    @Test
    void aPlayerIsHeldInConfigurationUntilEveryPackLoads() throws Exception {
        final ResourcePackSender sender = sender(release("v1", pack(CORE, "a"), pack(ICONS, "b")));
        final Player player = player();
        final Continuation world = held(sender, player);

        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.ACCEPTED));
        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));
        verify(world, never()).resume();

        sender.onStatus(status(player, ICONS, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));
        verify(world).resume();
        assertNull(sender.onConfiguration(configured(player)), "a server switch is not held");
    }

    @Test
    void packsThatLoadWhileAServerStartsNoLongerHoldThePlayer() throws Exception {
        final ResourcePackSender sender = sender(release("v1", pack(CORE, "a")));
        final Player player = player();

        sender.onSettings(new PlayerSettingsChangedEvent(player, mock(PlayerSettings.class)));
        verify(player).sendResourcePacks(any(ResourcePackRequest.class));
        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));

        assertNull(sender.onConfiguration(configured(player)));
        verify(player).sendResourcePacks(any(ResourcePackRequest.class));
    }

    @Test
    void packsStillLoadingWhenTheServerIsReadyHoldThePlayer() throws Exception {
        final ResourcePackSender sender = sender(release("v1", pack(CORE, "a")));
        final Player player = player();
        sender.onSettings(new PlayerSettingsChangedEvent(player, mock(PlayerSettings.class)));

        final Continuation world = held(sender, player);
        verify(world, never()).resume();
        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));

        verify(world).resume();
        verify(player).sendResourcePacks(any(ResourcePackRequest.class));
    }

    @Test
    void aReleaseThatComesWhileAServerStartsHoldsThePlayerToo() throws Exception {
        final PackRelease first = release("v1", pack(CORE, "a"));
        final ProxyServer proxy = mock(ProxyServer.class);
        final ResourcePackSender sender = new ResourcePackSender(proxy, logger, feedHolding(first));
        final Player player = player();
        when(proxy.getAllPlayers()).thenReturn(List.of(player));
        sender.onSettings(new PlayerSettingsChangedEvent(player, mock(PlayerSettings.class)));
        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));

        sender.onReleaseChanged(first, release("v2", pack(CORE, "a"), pack(ICONS, "b")));

        final Continuation world = held(sender, player);
        verify(world, never()).resume();
        sender.onStatus(status(player, ICONS, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));
        verify(world).resume();
    }

    @Test
    void aDeclinedPackNeverLetsThePlayerIntoTheWorld() throws Exception {
        final ResourcePackSender sender = sender(release("v1", pack(CORE, "a")));
        final Player player = player();
        final Continuation world = held(sender, player);

        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.DECLINED));

        assertEquals("core.resourcepack.declined", kick(player));
        verify(world, never()).resume();
    }

    @Test
    void aPackANewReleaseDropsNoLongerHoldsThePlayer() throws Exception {
        final PackRelease first = release("v1", pack(CORE, "a"), pack(MUSIC, "c"));
        final ProxyServer proxy = mock(ProxyServer.class);
        final ResourcePackSender sender = new ResourcePackSender(proxy, logger, feedHolding(first));
        final Player player = player();
        when(proxy.getAllPlayers()).thenReturn(List.of(player));
        final Continuation world = held(sender, player);
        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));

        sender.onReleaseChanged(first, release("v2", pack(CORE, "a")));

        verify(world).resume();
    }

    @Test
    void aRefusedSecondLoginOfTheSameAccountLeavesTheFirstOneHeld() throws Exception {
        final ResourcePackSender sender = sender(release("v1", pack(CORE, "a")));
        final Player player = player();
        final UUID account = player.getUniqueId();
        final Player second = mock(Player.class);
        when(second.getUniqueId()).thenReturn(account);
        final Continuation world = held(sender, player);

        sender.onDisconnect(disconnected(second));
        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));

        verify(world).resume();
    }

    @Test
    void aPlayerWhoJoinedOnAnEmptyReleaseStillGetsTheNextOne() throws Exception {
        final PackRelease empty = release("v1");
        final ProxyServer proxy = mock(ProxyServer.class);
        final ResourcePackSender sender = new ResourcePackSender(proxy, logger, feedHolding(empty));
        final Player player = player();
        when(proxy.getAllPlayers()).thenReturn(List.of(player));

        assertNull(sender.onConfiguration(configured(player)));
        verify(player, never()).sendResourcePacks(any(ResourcePackRequest.class));

        sender.onReleaseChanged(empty, release("v2", pack(CORE, "a")));
        verify(player).sendResourcePacks(any(ResourcePackRequest.class));
    }

    @Test
    void whenTheHoldRunsOutADownloadCarriesOnInTheWorldAndAnUnansweredPromptTurnsThePlayerAway() throws Exception {
        final ResourcePackSender sender = new ResourcePackSender(mock(ProxyServer.class), logger,
                feedHolding(release("v1", pack(CORE, "a"))), Duration.ofMillis(300));
        final Player downloading = player();
        final Player away = player();
        final Player left = player();
        final Continuation world = held(sender, downloading);
        final Continuation awayWorld = held(sender, away);
        held(sender, left);
        sender.onStatus(status(downloading, CORE, PlayerResourcePackStatusEvent.Status.ACCEPTED));
        sender.onDisconnect(disconnected(left));

        verify(world, timeout(5_000)).resume();
        verify(away, timeout(5_000)).disconnect(any());
        assertEquals("core.resourcepack.declined", kick(away));
        verify(awayWorld, never()).resume();
        verify(downloading, never()).disconnect(any());
        verify(left, never()).disconnect(any());
    }

    @Test
    void aPackDeclinedOrFailedAtJoinTurnsThePlayerAway() throws Exception {
        final ResourcePackSender sender = sender(release("v1", pack(CORE, "a"), pack(ICONS, "b")));
        final Player decliner = player();
        final Player unlucky = player();
        sender.onConfiguration(configured(decliner));
        sender.onConfiguration(configured(unlucky));

        sender.onStatus(status(decliner, CORE, PlayerResourcePackStatusEvent.Status.ACCEPTED));
        sender.onStatus(status(decliner, CORE, PlayerResourcePackStatusEvent.Status.DECLINED));
        sender.onStatus(status(unlucky, CORE, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));
        sender.onStatus(status(unlucky, ICONS, PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD));

        assertEquals("core.resourcepack.declined", kick(decliner));
        assertEquals("core.resourcepack.failed", kick(unlucky));
    }

    @Test
    void aPackThatFailsAfterJoinIsOnlyLogged() throws Exception {
        final ResourcePackSender sender = sender(release("v1", pack(CORE, "a")));
        final Player player = player();
        sender.onConfiguration(configured(player));
        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));

        sender.onStatus(status(player, CORE, PlayerResourcePackStatusEvent.Status.FAILED_RELOAD));
        sender.onStatus(status(player(), CORE, PlayerResourcePackStatusEvent.Status.SUCCESSFUL));

        verify(player, never()).disconnect(any());
        verify(logger).warn(anyString(), any(), any(), any());
    }

    @Test
    void aNewReleaseSendsOnlyChangedPacksAndTakesAwayDroppedOnes() throws Exception {
        final PackRelease first = release("v1", pack(CORE, "a"), pack(ICONS, "b"), pack(MUSIC, "c"));
        final ProxyServer proxy = mock(ProxyServer.class);
        final ResourcePackSender sender = new ResourcePackSender(proxy, logger, feedHolding(first));
        final Player joined = player();
        final Player stranger = player();
        when(proxy.getAllPlayers()).thenReturn(List.of(joined, stranger));
        sender.onConfiguration(configured(joined));

        sender.onReleaseChanged(null, first);
        sender.onReleaseChanged(first, release("v2", pack(CORE, "a"), pack(ICONS, "B"), pack(UUID.randomUUID(), "d")));

        final ArgumentCaptor<ResourcePackRequest> requests = ArgumentCaptor.forClass(ResourcePackRequest.class);
        verify(joined, times(2)).sendResourcePacks(requests.capture());
        final ResourcePackRequest update = requests.getAllValues().get(1);
        assertFalse(update.replace(), "an update adds to what the player has");
        assertEquals(2, update.packs().size());
        assertEquals(ICONS, update.packs().getFirst().id());
        verify(joined).removeResourcePacks(MUSIC);
        verify(stranger, never()).sendResourcePacks(any(ResourcePackRequest.class));

        sender.onReleaseChanged(first, first);
        verify(joined, times(2)).sendResourcePacks(any(ResourcePackRequest.class));
    }

    private ResourcePackSender sender(PackRelease release) throws Exception {
        return new ResourcePackSender(mock(ProxyServer.class), logger, feedHolding(release));
    }

    private PackReleaseFeed feedHolding(PackRelease release) throws Exception {
        final PackReleaseFeed feed = new PackReleaseFeed(config("database_url = \"\""), logger,
                channel -> Optional.of(release), (previous, current) -> {
        });
        listen(feed).accept(ReleaseMessages.PACK, Map.of(ReleaseMessages.CHANNEL, "staging", ReleaseMessages.MARKER, "1"));
        return feed;
    }

    private static BiConsumer<String, Map<String, String>> listen(PackReleaseFeed feed) {
        final ProxyBus bus = mock(ProxyBus.class);
        feed.listen(bus);
        @SuppressWarnings("unchecked") final ArgumentCaptor<BiConsumer<String, Map<String, String>>> handler =
                ArgumentCaptor.forClass(BiConsumer.class);
        verify(bus).subscribe(eq(ReleaseMessages.PACK), handler.capture());
        return handler.getValue();
    }

    private ProxyConfig config(String databaseLine) throws IOException {
        Files.writeString(dataDirectory.resolve("config.toml"), """
                [resourcepack]
                channel = "staging"
                %s
                """.formatted(databaseLine));
        return ProxyConfig.load(dataDirectory);
    }

    private static PackRelease release(String version, Map<String, Object>... packs) throws IOException {
        return new ObjectMapper().convertValue(Map.of("version", version, "packs", List.of(packs)), PackRelease.class);
    }

    private static Map<String, Object> pack(UUID id, String sha1) {
        return Map.of("name", "pack", "id", id.toString(), "url", "https://packs.example/" + sha1 + ".zip", "sha1", sha1);
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getUsername()).thenReturn("Steve");
        return player;
    }

    /** Starts the player's configuration and returns what Velocity resumes to let them into the world. */
    private static Continuation held(ResourcePackSender sender, Player player) {
        final EventTask task = sender.onConfiguration(configured(player));
        final Continuation continuation = mock(Continuation.class);
        task.execute(continuation);
        return continuation;
    }

    private static PlayerConfigurationEvent configured(Player player) {
        return new PlayerConfigurationEvent(player, mock(ServerConnection.class));
    }

    private static DisconnectEvent disconnected(Player player) {
        final DisconnectEvent event = mock(DisconnectEvent.class);
        when(event.getPlayer()).thenReturn(player);
        return event;
    }

    private static PlayerResourcePackStatusEvent status(Player player, UUID pack,
                                                        PlayerResourcePackStatusEvent.Status status) {
        final PlayerResourcePackStatusEvent event = mock(PlayerResourcePackStatusEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getPackId()).thenReturn(pack);
        when(event.getStatus()).thenReturn(status);
        return event;
    }

    private static ResourcePackRequest sentRequest(Player player) {
        final ArgumentCaptor<ResourcePackRequest> request = ArgumentCaptor.forClass(ResourcePackRequest.class);
        verify(player).sendResourcePacks(request.capture());
        return request.getValue();
    }

    private static String kick(Player player) {
        final ArgumentCaptor<Component> reason = ArgumentCaptor.forClass(Component.class);
        verify(player).disconnect(reason.capture());
        return ((TranslatableComponent) reason.getValue()).key();
    }

    /** Serves each path's answer, written as its status, a space, then its body. */
    private String serve(Map<String, String> answers) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            final String answer = answers.getOrDefault(exchange.getRequestURI().getPath(), "404 ");
            final byte[] body = answer.substring(4).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(Integer.parseInt(answer.substring(0, 3)), body.length == 0 ? -1 : body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }
}
