package me.mykindos.betterpvp.proxy.buildserver;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.tree.RootCommandNode;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.event.command.CommandExecuteEvent;
import com.velocitypowered.api.event.command.PlayerAvailableCommandsEvent;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.ConnectionRequestBuilder;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import com.velocitypowered.api.proxy.server.ServerInfo;
import com.velocitypowered.api.scheduler.ScheduledTask;
import com.velocitypowered.api.scheduler.Scheduler;
import me.mykindos.betterpvp.network.protocol.BuildMessages;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import me.mykindos.betterpvp.network.protocol.PlayerRoster;
import me.mykindos.betterpvp.proxy.network.FirstServers;
import me.mykindos.betterpvp.proxy.network.PlayerPresence;
import me.mykindos.betterpvp.proxy.network.ProxyBus;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.helpers.NOPLogger;

import java.net.InetSocketAddress;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Going to the build server")
class BuildServerAccessTest {

    private final ProxyServer proxy = mock(ProxyServer.class);
    private final ProxyBus bus = mock(ProxyBus.class);
    private final PlayerPresence presence = mock(PlayerPresence.class);
    private final FirstServers firstServers = mock(FirstServers.class);
    private final CompletableFuture<ConnectionRequestBuilder.Result> connecting = new CompletableFuture<>();
    private final Deque<Runnable> scheduled = new ArrayDeque<>();
    private final RegisteredServer build = server("build-7xk2p-9fj4d");
    private final RegisteredServer spawn = server("spawn-abcde-fghij");
    private final Player player = player("Mira");

    private final BuildAccess access = new BuildAccess();
    private final BuildTrips trips = new BuildTrips(proxy, bus, presence,
            new BuildServer(new Object(), proxy, bus, NOPLogger.NOP_LOGGER), access, firstServers);
    private final BuildListener listener = new BuildListener(proxy, access, trips);

    @BeforeEach
    void setUp() {
        final Scheduler scheduler = mock(Scheduler.class);
        when(proxy.getScheduler()).thenReturn(scheduler);
        when(scheduler.buildTask(any(), any(Runnable.class))).thenAnswer(call -> {
            final Scheduler.TaskBuilder builder = mock(Scheduler.TaskBuilder.class, RETURNS_SELF);
            when(builder.schedule()).thenAnswer(ignored -> {
                scheduled.add(call.getArgument(1));
                return mock(ScheduledTask.class);
            });
            return builder;
        });
        when(bus.origin()).thenReturn("proxy-a");
        serverIsOff();
        on(spawn);
    }

    private RegisteredServer server(String name) {
        final RegisteredServer server = mock(RegisteredServer.class);
        when(server.getServerInfo()).thenReturn(new ServerInfo(name, InetSocketAddress.createUnresolved(name, 25565)));
        when(proxy.getServer(name)).thenReturn(Optional.of(server));
        return server;
    }

    private Player player(String name) {
        final Player created = mock(Player.class);
        final UUID uuid = UUID.randomUUID();
        when(created.getUniqueId()).thenReturn(uuid);
        when(created.getUsername()).thenReturn(name);
        final ConnectionRequestBuilder request = mock(ConnectionRequestBuilder.class);
        when(request.connect()).thenReturn(connecting);
        when(created.createConnectionRequest(any())).thenReturn(request);
        when(proxy.getPlayer(uuid)).thenReturn(Optional.of(created));
        when(presence.find(name)).thenReturn(Optional.of(new PlayerRoster.Entry(uuid, name, "proxy-b")));
        return created;
    }

    private void on(RegisteredServer server) {
        final ServerConnection connection = mock(ServerConnection.class);
        when(connection.getServer()).thenReturn(server);
        when(player.getCurrentServer()).thenReturn(Optional.of(connection));
    }

    private void serverIsOff() {
        placementAnswers(Map.of(PlacementMessages.OUTCOME, PlacementMessages.UNAVAILABLE));
    }

    private void serverIsUp() {
        placementAnswers(Map.of(PlacementMessages.OUTCOME, PlacementMessages.ALLOCATED,
                PlacementMessages.SERVER, "build-7xk2p-9fj4d"));
    }

    private void placementAnswers(Map<String, String> answer) {
        when(bus.ask(eq(PlacementMessages.PLACE_ROLE), any(), any())).thenReturn(CompletableFuture.completedFuture(answer));
    }

    private void retry() {
        scheduled.remove().run();
    }

    private void makeBuilder() {
        when(player.hasPermission(BuildAccess.JOIN)).thenReturn(true);
    }

    /** @return whether the proxy kept the command to itself */
    private boolean type(CommandSource source, String command) {
        final CommandExecuteEvent event = new CommandExecuteEvent(source, command);
        listener.onCommand(event);
        return !event.getResult().isAllowed();
    }

    private boolean entersBuildServer() {
        final ServerPreConnectEvent event = new ServerPreConnectEvent(player, build, spawn);
        listener.onPreConnect(event);
        return event.getResult().isAllowed();
    }

    private static Component message(String key) {
        return argThat(sent -> sent instanceof TranslatableComponent translatable && translatable.key().equals(key));
    }

    @Test
    @DisplayName("a builder is moved once the server they started is up")
    void startsAndMoves() {
        makeBuilder();
        assertTrue(type(player, "server build"));
        verify(player).sendMessage(message("proxy.build.starting"));
        retry();
        verify(player, never()).createConnectionRequest(any());

        serverIsUp();
        retry();
        verify(player).createConnectionRequest(build);
        verify(player, times(1)).sendMessage(any(Component.class));
        assertTrue(scheduled.isEmpty());
    }

    @Test
    @DisplayName("a builder goes straight there when it is already running")
    void movesAtOnce() {
        makeBuilder();
        serverIsUp();
        type(player, "SERVER Build");

        verify(player).createConnectionRequest(build);
        verify(player, never()).sendMessage(any(Component.class));
    }

    @Test
    @DisplayName("asking again while it starts calls the trip off")
    void cancels() {
        makeBuilder();
        type(player, "server build");
        type(player, "server build");
        verify(player).sendMessage(message("proxy.build.cancelled"));

        serverIsUp();
        retry();
        verify(player, never()).createConnectionRequest(any());
        assertTrue(scheduled.isEmpty());
    }

    @Test
    @DisplayName("a builder stays where they are, and is told, when it never starts")
    void givesUp() {
        makeBuilder();
        type(player, "server build");
        while (!scheduled.isEmpty()) {
            retry();
        }

        verify(bus, times(BuildServer.ATTEMPTS)).ask(anyString(), any(), any());
        verify(player).sendMessage(message("proxy.build.unavailable"));
        verify(player, never()).createConnectionRequest(any());
    }

    @Test
    @DisplayName("Placement not answering counts as not started yet")
    void survivesPlacementFailing() {
        makeBuilder();
        when(bus.ask(anyString(), any(), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException()));
        type(player, "server build");

        serverIsUp();
        retry();
        verify(player).createConnectionRequest(build);
    }

    @Test
    @DisplayName("nothing may follow /server build")
    void refusesArguments() {
        makeBuilder();
        assertTrue(type(player, "server build spawn"));
        verify(player).sendMessage(message("proxy.build.usage"));
        verify(bus, never()).ask(anyString(), any(), any());
    }

    @Test
    @DisplayName("a player who is no builder cannot start it, and their command goes on to the game server")
    void othersCannotStartIt() {
        assertFalse(type(player, "server build"));
        assertFalse(type(player, "send Mira build"));
        verify(bus, never()).ask(anyString(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"server", "server camp-1", "send Mira camp-1", "send Mira", "leave", "leave now", "help"})
    @DisplayName("every other command goes on to the game server")
    void leavesOtherCommandsAlone(String command) {
        makeBuilder();
        when(player.hasPermission(BuildAccess.SEND)).thenReturn(true);
        assertFalse(type(player, command));
    }

    @Test
    @DisplayName("without the permission every way in is refused, and other servers stay open")
    void guardsEveryRoute() {
        assertFalse(entersBuildServer());
        verify(player).sendMessage(message("proxy.build.denied"));

        final ServerPreConnectEvent redirected = new ServerPreConnectEvent(player, spawn, null);
        redirected.setResult(ServerPreConnectEvent.ServerResult.allowed(build));
        listener.onPreConnect(redirected);
        assertFalse(redirected.getResult().isAllowed());

        final ServerPreConnectEvent elsewhere = new ServerPreConnectEvent(player, spawn, null);
        listener.onPreConnect(elsewhere);
        assertTrue(elsewhere.getResult().isAllowed());
    }

    @Test
    @DisplayName("a builder gets in as often as they like")
    void letsBuildersIn() {
        makeBuilder();
        assertTrue(entersBuildServer());
        assertTrue(entersBuildServer());
    }

    @Test
    @DisplayName("an administrator sends someone there once the server is up, whichever proxy they are on")
    void sends() {
        final CommandSource admin = mock(CommandSource.class);
        when(admin.hasPermission(BuildAccess.SEND)).thenReturn(true);
        assertTrue(type(admin, "send Mira build"));
        verify(admin).sendMessage(message("proxy.build.send.starting"));
        verify(bus, never()).publish(anyString(), any());

        serverIsUp();
        retry();
        verify(bus).publish(BuildMessages.VISIT, Map.of(BuildMessages.PLAYER, player.getUniqueId().toString()));
        verify(admin).sendMessage(message("proxy.build.send.sent"));
    }

    @Test
    @DisplayName("an administrator hears when the player is not online or the server did not start")
    void tellsTheSender() {
        final CommandSource admin = mock(CommandSource.class);
        when(admin.hasPermission(BuildAccess.SEND)).thenReturn(true);
        when(presence.find("Nobody")).thenReturn(Optional.empty());
        type(admin, "send Nobody build");
        verify(admin).sendMessage(message("proxy.build.send.not-online"));

        type(admin, "send Mira build");
        while (!scheduled.isEmpty()) {
            retry();
        }
        verify(admin).sendMessage(message("proxy.build.unavailable"));
        verify(bus, never()).publish(anyString(), any());
    }

    @Test
    @DisplayName("a sent player gets in for that visit only")
    void visitsOnce() {
        serverIsUp();
        trips.visit(Map.of(BuildMessages.PLAYER, player.getUniqueId().toString()));
        verify(player).createConnectionRequest(build);

        assertTrue(entersBuildServer());
        assertFalse(entersBuildServer());
    }

    @Test
    @DisplayName("a visit waits until this proxy knows the server too")
    void visitWaitsForTheServer() {
        trips.visit(Map.of(BuildMessages.PLAYER, player.getUniqueId().toString()));
        verify(player, never()).createConnectionRequest(any());

        serverIsUp();
        retry();
        verify(player).createConnectionRequest(build);
    }

    @Test
    @DisplayName("a visit is gone when the move failed before anyone let the player in")
    void failedVisitExpires() {
        serverIsUp();
        trips.visit(Map.of(BuildMessages.PLAYER, player.getUniqueId().toString()));
        connecting.completeExceptionally(new IllegalStateException("another move was under way"));

        assertFalse(entersBuildServer());
    }

    @Test
    @DisplayName("a second login that was turned away does not call off the trip")
    void survivesATurnedAwayLogin() {
        makeBuilder();
        type(player, "server build");
        final UUID uuid = player.getUniqueId();
        final Player turnedAway = mock(Player.class);
        when(turnedAway.getUniqueId()).thenReturn(uuid);
        listener.onDisconnect(new DisconnectEvent(turnedAway, DisconnectEvent.LoginStatus.CONFLICTING_LOGIN));

        serverIsUp();
        retry();
        verify(player).createConnectionRequest(build);
    }

    @Test
    @DisplayName("leaving the network calls the trip off")
    void disconnectCancels() {
        makeBuilder();
        type(player, "server build");
        listener.onDisconnect(new DisconnectEvent(player, DisconnectEvent.LoginStatus.SUCCESSFUL_LOGIN));

        serverIsUp();
        retry();
        verify(player, never()).createConnectionRequest(any());
    }

    @Test
    @DisplayName("everyone cannot be sent at once")
    void refusesAll() {
        when(player.hasPermission(BuildAccess.SEND)).thenReturn(true);
        assertTrue(type(player, "send all build"));
        verify(player).sendMessage(message("proxy.build.send.usage"));
        verify(bus, never()).publish(anyString(), any());
    }

    @Test
    @DisplayName("a visit for a player on another proxy is ignored")
    void ignoresOtherProxiesPlayers() {
        final UUID elsewhere = UUID.randomUUID();
        when(proxy.getPlayer(elsewhere)).thenReturn(Optional.empty());
        trips.visit(Map.of(BuildMessages.PLAYER, elsewhere.toString()));
        verify(player, never()).createConnectionRequest(any());
    }

    @Test
    @DisplayName("/leave takes anyone on it back to where a join would put them")
    void leaves() {
        on(build);
        when(firstServers.serverFor(player.getUniqueId()))
                .thenReturn(CompletableFuture.completedFuture(Optional.of("spawn-abcde-fghij")));
        assertTrue(type(player, "leave"));
        verify(player).createConnectionRequest(spawn);
    }

    @ParameterizedTest
    @ValueSource(strings = {"server", "server build", "server camp-1"})
    @DisplayName("/server on it tells anyone how to go back")
    void alreadyThere(String command) {
        on(build);
        assertTrue(type(player, command));
        verify(player).sendMessage(message("proxy.build.already-here"));
        assertEquals(0, scheduled.size());
    }

    /** What the player can autocomplete on a server that sends {@code root}. */
    private Set<String> completions(RootCommandNode<Object> root, String typed) {
        listener.onAvailableCommands(new PlayerAvailableCommandsEvent(player, root));
        final CommandDispatcher<Object> dispatcher = new CommandDispatcher<>(root);
        return dispatcher.getCompletionSuggestions(dispatcher.parse(typed, player)).join().getList().stream()
                .map(Suggestion::getText).collect(Collectors.toSet());
    }

    @Test
    @DisplayName("/server build autocompletes for builders, beside what the server's own /server offers")
    void completesServerBuild() {
        assertEquals(Set.of(), completions(new RootCommandNode<>(), "server "));

        makeBuilder();
        assertEquals(Set.of("build"), completions(new RootCommandNode<>(), "server "));

        final RootCommandNode<Object> staff = new RootCommandNode<>();
        staff.addChild(LiteralArgumentBuilder.literal("server")
                .then(RequiredArgumentBuilder.argument("args", StringArgumentType.greedyString())
                        .suggests((context, suggestions) -> suggestions.suggest("camp-1").buildFuture())).build());
        assertEquals(Set.of("build", "camp-1"), completions(staff, "server "));
    }

    @Test
    @DisplayName("/leave autocompletes on the build server only, for anyone")
    void completesLeave() {
        assertEquals(Set.of(), completions(new RootCommandNode<>(), "le"));
        on(build);
        assertEquals(Set.of("leave"), completions(new RootCommandNode<>(), "le"));
    }
}
