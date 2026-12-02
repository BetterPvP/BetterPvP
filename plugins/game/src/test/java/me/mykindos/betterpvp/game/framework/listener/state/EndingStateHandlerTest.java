package me.mykindos.betterpvp.game.framework.listener.state;

import com.sun.net.httpserver.HttpServer;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.utilities.model.display.title.TitleComponent;
import me.mykindos.betterpvp.core.utilities.model.display.title.TitleQueue;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.ServerTickManager;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * What players see and hear as a match ends, what the results webhook reports, and how the server recovers after.
 */
class EndingStateHandlerTest {

    private final Domination game = mock(Domination.class);
    private final PlayerController playerController = mock(PlayerController.class);
    private final ServerTickManager ticks = mock(ServerTickManager.class);
    private final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final Map<Player, TitleQueue> titles = new HashMap<>();
    private final Map<Player, Participant> participants = new LinkedHashMap<>();
    private final Map<Player, Participant> spectators = new LinkedHashMap<>();
    private final Team red = new Team(TeamProperties.defaultRed(4), new HashSet<>());
    private final Team blue = new Team(TeamProperties.defaultBlue(4), new HashSet<>());
    private ServerMock server;
    private ServerController controller;
    private String webhook = "";
    private HttpServer discord;
    private boolean webhookCalled;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock(new TickingServer(ticks));
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        when(game.getParticipants()).thenReturn(new HashSet<>(List.of(red, blue)));
        when(game.getWinnerDescription()).thenReturn(Component.text("Red won the game!"));
        when(playerController.getParticipants()).thenReturn(participants);
        when(playerController.getSpectators()).thenReturn(spectators);
        @SuppressWarnings("unchecked") final TypedConfig<GameResultsConfig> config = mock(TypedConfig.class);
        when(config.get()).thenAnswer(invocation -> new GameResultsConfig(webhook));

        controller = TestServerControllers.create();
        new EndingStateHandler(controller, playerController, clientManager, plugin, config);
        controller.setGame(game);
        controller.transitionTo(GameState.STARTING);
        controller.transitionTo(GameState.IN_GAME);
    }

    @AfterEach
    void tearDown() {
        if (discord != null) {
            discord.stop(0);
        }
        MockBukkit.unmock();
    }

    @Test
    void theServerSlowsDownForTheEndingAndSpeedsUpAfter() {
        winner(red);
        controller.transitionTo(GameState.ENDING);
        verify(ticks).setTickRate(5f);

        controller.transitionTo(GameState.WAITING);
        verify(ticks).setTickRate(20f);
    }

    @Test
    void winnersSeeVictoryLosersDefeatAndSpectatorsTheEnd() {
        final PlayerMock winner = join(red);
        final PlayerMock loser = join(blue);
        final PlayerMock watcher = spectate();
        winner(red);

        controller.transitionTo(GameState.ENDING);

        assertEquals("VICTORY", title(winner));
        assertEquals("DEFEAT", title(loser));
        assertEquals("Game Ended", title(watcher));
    }

    @Test
    void theWinnerIsAnnounced() {
        final PlayerMock player = join(red);
        winner(red);

        controller.transitionTo(GameState.ENDING);

        assertTrue(chat(player).contains("Red won the game!"));
    }

    @Test
    void aMatchNobodyWonSaysSo() {
        final PlayerMock player = join(red);
        when(game.getWinners()).thenReturn(List.of());

        controller.transitionTo(GameState.ENDING);

        assertTrue(chat(player).contains("Nobody won the game..."));
    }

    @Test
    void participantsLeaveTheEndingWithEmptyInventories() {
        final PlayerMock player = join(red);
        player.getInventory().addItem(new ItemStack(Material.DIAMOND_SWORD));
        winner(red);

        controller.transitionTo(GameState.ENDING);
        controller.transitionTo(GameState.WAITING);

        assertTrue(player.getInventory().isEmpty());
    }

    @Test
    void theResultsGoToTheWebhookWithEveryTeamListed() throws Exception {
        final CompletableFuture<String> posted = listen();
        join(red, "Alice");
        join(blue, "Bob");
        winner(red);

        controller.transitionTo(GameState.ENDING);
        final String body = posted.get(10, TimeUnit.SECONDS);

        assertTrue(body.contains("Game Victory"), body);
        assertTrue(body.contains("🏆 Alice"), body);
        assertTrue(body.contains("⚔️ Bob"), body);
    }

    @Test
    void noWebhookIsSentWhenNoneIsSet() throws Exception {
        listen();
        webhook = "";
        join(red);
        winner(red);

        controller.transitionTo(GameState.ENDING);
        server.getScheduler().waitAsyncTasksFinished();

        assertFalse(webhookCalled);
    }

    @Test
    @Disabled("CLANS-242: a draw's Total Players counts teams, not players")
    void aDrawReportsHowManyPlayersTookPart() throws Exception {
        final CompletableFuture<String> posted = listen();
        join(red, "Alice");
        join(red, "Carol");
        join(blue, "Bob");
        when(game.getWinners()).thenReturn(List.of());

        controller.transitionTo(GameState.ENDING);
        final String body = posted.get(10, TimeUnit.SECONDS);

        assertTrue(body.matches("(?s).*\"Total Players\",\"value\":\"3\".*"), body);
    }

    @Test
    @Disabled("CLANS-243: the results embed is always green, so a draw looks like a win")
    void aDrawIsReportedInTheDrawColour() throws Exception {
        final CompletableFuture<String> posted = listen();
        join(red, "Alice");
        when(game.getWinners()).thenReturn(List.of());

        controller.transitionTo(GameState.ENDING);
        final String body = posted.get(10, TimeUnit.SECONDS);

        assertTrue(body.contains("\"color\":" + (150 << 16 | 150 << 8 | 150)), body);
    }

    private CompletableFuture<String> listen() throws IOException {
        final CompletableFuture<String> posted = new CompletableFuture<>();
        discord = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        discord.createContext("/", exchange -> {
            webhookCalled = true;
            posted.complete(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        discord.start();
        webhook = "http://127.0.0.1:" + discord.getAddress().getPort() + "/webhook";
        return posted;
    }

    @SuppressWarnings("unchecked")
    private void winner(Team team) {
        when(game.getWinners()).thenReturn((List) List.of(team));
    }

    private PlayerMock join(Team team) {
        return join(team, null);
    }

    private PlayerMock join(Team team, String name) {
        final PlayerMock player = name == null ? server.addPlayer() : server.addPlayer(name);
        final Participant participant = new Participant(player, mock(Client.class));
        team.getParticipants().add(participant);
        participants.put(player, participant);
        gamer(player);
        return player;
    }

    private PlayerMock spectate() {
        final PlayerMock player = server.addPlayer();
        spectators.put(player, new Participant(player, mock(Client.class)));
        gamer(player);
        return player;
    }

    private void gamer(Player player) {
        final Gamer gamer = mock(Gamer.class);
        final TitleQueue queue = mock(TitleQueue.class);
        when(gamer.getTitleQueue()).thenReturn(queue);
        when(clientManager.search().online(player).getGamer()).thenReturn(gamer);
        titles.put(player, queue);
    }

    private String title(Player player) {
        final ArgumentCaptor<TitleComponent> shown = ArgumentCaptor.forClass(TitleComponent.class);
        verify(titles.get(player)).add(eq(-10), shown.capture());
        return PlainTextComponentSerializer.plainText().serialize(shown.getValue().getProvider().apply(null));
    }

    private static String chat(PlayerMock player) {
        final StringBuilder seen = new StringBuilder();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            seen.append(PlainTextComponentSerializer.plainText().serialize(message)).append('\n');
        }
        return seen.toString();
    }

    // MockBukkit has no tick manager, and the ending slows the server through it
    private static final class TickingServer extends ServerMock {

        private final ServerTickManager ticks;

        private TickingServer(ServerTickManager ticks) {
            this.ticks = ticks;
        }

        @Override
        public @NotNull ServerTickManager getServerTickManager() {
            return ticks;
        }
    }
}
