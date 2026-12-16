package me.mykindos.betterpvp.core.command.commands.admin;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.loader.CoreCommandLoader;
import me.mykindos.betterpvp.core.content.manifest.ManifestPublisher;
import me.mykindos.betterpvp.core.framework.net.Arrival;
import me.mykindos.betterpvp.core.framework.net.LabelLeases;
import me.mykindos.betterpvp.core.framework.net.LocalSiteDirectory;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.framework.server.CrossServerMessageService;
import me.mykindos.betterpvp.core.framework.server.ServerMessage;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator.LocatedPlayer;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackService;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineHuman;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Staff commands that reach across the network: messaging staff on any server, finding and moving players, going to
 * another server, the completions they share, and core's reload.
 */
class NetworkCommandsTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private Realm realm;
    private final Core core = mock(Core.class);
    private final Map<UUID, Client> clients = new HashMap<>();
    private final Map<String, Client> offline = new HashMap<>();
    private final ClientManager clientManager = mock(ClientManager.class);
    private final CrossServerMessageService crossServer = mock(CrossServerMessageService.class);
    private final ServerLabel serverLabel = mock(ServerLabel.class);
    private final SiteHosts hosts = mock(SiteHosts.class);
    private final PlayerTransfer transfer = mock(PlayerTransfer.class);
    private final NetworkRoster roster = mock(NetworkRoster.class);
    private final NetworkCompletions completions = mock(NetworkCompletions.class);

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        realm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(1, new Server(1, "clans-1"), new Season(1, "One", LocalDate.now())));
        when(clientManager.search()).thenAnswer(call -> new SearchEngineBase<>(this::stored, this::storedOffline, this::named));
        when(clientManager.search(any(CommandSender.class))).thenAnswer(call ->
                new SearchEngineHuman<>(call.getArgument(0), this::stored, this::storedOffline, this::named));
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(realm);
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Messaging staff needs a name and words, reaches an online match, and tells the staff member by sound")
    void adminMessageToAPlayerHere() {
        final AdminMessageCommand command = new AdminMessageCommand(core, clientManager, crossServer, completions);
        final PlayerMock player = join("Steve", Rank.PLAYER);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);

        command.execute(player, client(player));
        command.execute(player, client(player), "Mod");
        assertEquals(List.of("core.command.adminmessage.usage", "core.command.adminmessage.message_required"), keys(player));

        command.execute(player, client(player), "Mod", "help", "please");

        final ServerMessage sent = broadcast();
        assertEquals("AdminDirectMessage", sent.getChannel());
        assertEquals("help please", sent.getMessage());
        assertEquals(player.getUniqueId().toString(), sent.getMetadata().get("sender"));
        assertEquals(mod.getUniqueId().toString(), sent.getMetadata().get("target"));
        assertEquals(mod.getUniqueId().toString(), client(player).getGamer().getLastAdminMessenger());
        assertEquals(Rank.HELPER, command.getRequiredRank());
        assertEquals("PLAYER", command.getArgumentType(1));
        assertEquals("NONE", command.getArgumentType(2));
    }

    @Test
    @DisplayName("Two online matches ask which, and a player on another server is reached only while they're online")
    void adminMessageElsewhere() {
        final AdminMessageCommand command = new AdminMessageCommand(core, clientManager, crossServer, completions);
        final PlayerMock player = join("Steve", Rank.PLAYER);
        join("Alex", Rank.PLAYER);
        join("Alice", Rank.PLAYER);

        command.execute(player, client(player), "Al", "hi");
        assertEquals(List.of("core.search.matches_for", "core.search.possible_matches"), keys(player));

        final Client away = elsewhere("Remote");
        when(crossServer.isPlayerOnline("Remote")).thenReturn(CompletableFuture.completedFuture(false));
        command.execute(player, client(player), "Remote", "hi");
        eventually(() -> assertEquals(List.of("core.search.matches_for"), keys(player)));
        verify(crossServer, never()).broadcast(any());

        when(crossServer.isPlayerOnline("Remote")).thenReturn(CompletableFuture.completedFuture(true));
        command.execute(player, client(player), "Remote", "hi");
        eventually(() -> verify(crossServer).broadcast(any()));
        assertEquals(away.getUuid(), client(player).getGamer().getLastAdminMessenger());

        command.execute(player, client(player), "Nobody", "hi");
        eventually(() -> assertEquals(List.of("core.search.matches_for"), keys(player)));
        verify(crossServer, times(1)).broadcast(any());

        when(completions.players("R")).thenReturn(List.of("Remote"));
        assertEquals(List.of("Remote"), command.processTabComplete(player, new String[]{"R"}));
        assertEquals(List.of(), command.processTabComplete(player, new String[]{"Remote", "h"}));
    }

    @Test
    @DisplayName("A staff reply goes back to the last messenger while they're online anywhere, and says when it can't")
    void adminReply() {
        final AdminReplyCommand command = new AdminReplyCommand(core, clientManager, crossServer);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        final Gamer gamer = client(mod).getGamer();

        command.execute(mod, client(mod));
        command.execute(mod, client(mod), "hi");
        assertEquals(List.of("core.command.adminreply.message_required", "core.command.adminreply.no_previous_target"),
                keys(mod));

        gamer.setLastAdminMessenger(UUID.randomUUID().toString());
        command.execute(mod, client(mod), "hi");
        eventually(() -> assertTrue(keys(mod).contains("core.command.adminreply.no_online_target")));

        final Client away = elsewhere("Remote");
        gamer.setLastAdminMessenger(away.getUuid());
        when(crossServer.isPlayerOnline("Remote")).thenReturn(CompletableFuture.completedFuture(false));
        command.execute(mod, client(mod), "hi");
        eventually(() -> assertEquals(List.of("core.command.adminreply.no_online_target"), keys(mod)));

        when(crossServer.isPlayerOnline("Remote")).thenReturn(CompletableFuture.completedFuture(true));
        command.execute(mod, client(mod), "all", "good");
        eventually(() -> assertEquals("all good", broadcast().getMessage()));
        assertEquals(away.getUniqueId().toString(), broadcast().getMetadata().get("target"));
        assertEquals(Rank.HELPER, command.getRequiredRank());
    }

    @Test
    @DisplayName("Find names the server and proxy a player is on, says when they're moving or offline, and when it can't ask")
    void find() {
        final PlayerLocator locator = mock(PlayerLocator.class);
        final FindCommand command = new FindCommand(locator, completions);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        when(locator.locate()).thenReturn(CompletableFuture.completedFuture(List.of(
                new LocatedPlayer(whereabouts("Alex", "server-a"), "clans-1"),
                new LocatedPlayer(whereabouts("Bob", null), null))));

        command.execute(mod, new String[0]);
        command.execute(mod, new String[]{"alex"});
        command.execute(mod, new String[]{"Bob"});
        command.execute(mod, client(mod), "Nobody");

        assertEquals(List.of("core.command.find.usage", "core.command.find.message", "core.command.find.moving",
                "core.command.find.offline"), keys(mod));

        when(locator.locate()).thenReturn(CompletableFuture.failedFuture(new IOException("down")));
        command.execute(mod, client(mod), "Alex");
        assertEquals(List.of("core.command.find.failed"), keys(mod));
        assertEquals(Rank.HELPER, command.getRequiredRank());
        assertEquals("NONE", command.getArgumentType(1));
        when(completions.players("A")).thenReturn(List.of("Alex"));
        assertEquals(List.of("Alex"), command.processTabComplete(mod, new String[]{"A"}));
        assertEquals(List.of(), command.processTabComplete(mod, new String[0]));
    }

    @Test
    @DisplayName("Going to a server allocates it first, then sends the player marked as direct, and says when it's here or unavailable")
    void serverCommand() throws IOException {
        final LocalSiteDirectory directory = new LocalSiteDirectory();
        final ServerCommand command = new ServerCommand(core, serverLabel, hosts, directory, transfer, completions);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        when(serverLabel.resolve("here")).thenReturn("clans-1");
        when(serverLabel.get()).thenReturn("clans-one");
        when(serverLabel.resolve("hub")).thenReturn("hub-server");
        when(serverLabel.resolve("broken")).thenThrow(new IOException("no labels"));
        when(serverLabel.resolve("full")).thenReturn("full-server");
        when(hosts.allocate("hub-server")).thenReturn(CompletableFuture.completedFuture(true));
        when(hosts.allocate("full-server")).thenReturn(CompletableFuture.completedFuture(false));

        command.execute(mod, client(mod));
        assertEquals(List.of("core.command.server.usage"), keys(mod));
        command.execute(mod, client(mod), "here");
        eventually(() -> assertEquals(List.of("core.command.server.already_here"), keys(mod)));
        command.execute(mod, client(mod), "full");
        eventually(() -> assertEquals(List.of("core.command.server.unavailable"), keys(mod)));
        command.execute(mod, client(mod), "broken");
        eventually(() -> assertEquals(List.of("core.command.server.unavailable"), keys(mod)));
        verify(transfer, never()).transfer(any(Player.class), anyString());

        command.execute(mod, client(mod), "hub");
        eventually(() -> verify(transfer).transfer(mod, "hub-server"));
        final Arrival marked = directory.claimArrival(mod.getUniqueId()).join().orElseThrow();
        assertTrue(marked.isDirect(), "the target must put staff nowhere but on the server");
        assertEquals("hub-server", marked.getInstance().getServer());
        assertEquals(List.of("core.command.server.sending"), keys(mod));
        assertEquals(Rank.HELPER, command.getRequiredRank());
        when(completions.labels("h")).thenReturn(List.of("hub"));
        assertEquals(List.of("hub"), command.processTabComplete(mod, new String[]{"h"}));
        assertEquals(List.of(), command.processTabComplete(mod, new String[]{"hub", "x"}));
    }

    @Test
    @DisplayName("Send moves one player or everyone not already there, once the server is allocated")
    void send() throws IOException {
        final LocalSiteDirectory directory = new LocalSiteDirectory();
        final SendCommand command = new SendCommand(serverLabel, hosts, directory, transfer, roster, completions);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        final PlayerWhereabouts alex = whereabouts("Alex", "clans-1");
        final PlayerWhereabouts bob = whereabouts("Bob", "hub-server");
        final PlayerWhereabouts cat = whereabouts("Cat", "clans-1");
        when(roster.online()).thenReturn(CompletableFuture.completedFuture(List.of(alex, bob, cat)));
        when(serverLabel.resolve("hub")).thenReturn("hub-server");
        when(serverLabel.resolve("full")).thenReturn("full-server");
        when(hosts.allocate("hub-server")).thenReturn(CompletableFuture.completedFuture(true));
        when(hosts.allocate("full-server")).thenReturn(CompletableFuture.completedFuture(false));

        command.execute(mod, client(mod), "Alex");
        assertEquals(List.of("core.command.send.usage"), keys(mod));
        command.execute(mod, client(mod), "Bob", "hub");
        eventually(() -> assertEquals(List.of("core.command.send.already_there"), keys(mod)));
        command.execute(mod, client(mod), "Nobody", "hub");
        eventually(() -> assertEquals(List.of("core.command.send.not_online"), keys(mod)));
        command.execute(mod, client(mod), "Alex", "full");
        eventually(() -> assertEquals(List.of("core.command.send.unavailable"), keys(mod)));

        command.execute(mod, client(mod), "alex", "hub");
        eventually(() -> assertEquals(List.of("core.command.send.sending"), keys(mod)));
        eventually(() -> verify(transfer).transfer(alex.getPlayer(), "hub-server"));
        final Arrival marked = directory.claimArrival(alex.getPlayer()).join().orElseThrow();
        assertTrue(marked.isDirect(), "a sent player must be put nowhere but on the server");
        assertEquals("hub-server", marked.getInstance().getServer());

        command.execute(mod, client(mod), "all", "hub");
        eventually(() -> assertEquals(List.of("core.command.send.sending_all"), keys(mod)));
        eventually(() -> verify(transfer).transfer(cat.getPlayer(), "hub-server"));
        verify(transfer, never()).transfer(eq(bob.getPlayer()), anyString());
        assertEquals(Rank.HELPER, command.getRequiredRank());
        assertEquals("NONE", command.getArgumentType(1));
    }

    @Test
    @DisplayName("A failed label lookup when sending is reported as unavailable, and completion offers all, players and labels")
    void sendFailuresAndCompletion() throws IOException {
        final SendCommand command = new SendCommand(serverLabel, hosts, new LocalSiteDirectory(), transfer, roster,
                completions);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        when(serverLabel.resolve("broken")).thenThrow(new IOException("no labels"));

        command.execute(mod, client(mod), "all", "broken");
        eventually(() -> assertEquals(List.of("core.command.send.unavailable"), keys(mod)));

        when(completions.players("a")).thenReturn(List.of("Alex"));
        when(completions.players("B")).thenReturn(List.of("Bob"));
        when(completions.labels("h")).thenReturn(List.of("hub"));
        assertEquals(List.of("all", "Alex"), command.processTabComplete(mod, new String[]{"a"}));
        assertEquals(List.of("Bob"), command.processTabComplete(mod, new String[]{"B"}));
        assertEquals(List.of("hub"), command.processTabComplete(mod, new String[]{"Bob", "h"}));
        assertEquals(List.of(), command.processTabComplete(mod, new String[]{"Bob", "hub", "x"}));
    }

    @Test
    @DisplayName("Completions come from the last network fetch, and visible players add this server's unhidden ones")
    void completions() throws IOException {
        final NetworkLayer network = mock(NetworkLayer.class);
        final LabelLeases labels = mock(LabelLeases.class);
        when(network.labels()).thenReturn(labels);
        when(labels.labelsByServer()).thenReturn(Map.of("a", "hub", "b", "Clans-1", "c", "clans-2"));
        when(roster.online()).thenReturn(CompletableFuture.completedFuture(List.of(
                whereabouts("Zed", "a"), whereabouts("alex", "b"), whereabouts("Steve", "b"))));
        final NetworkCompletions real = new NetworkCompletions(network, roster);
        assertEquals(List.of(), real.labels(""));

        real.refresh();
        eventually(() -> assertEquals(List.of("Clans-1", "clans-2"), real.labels("cl")));
        assertEquals(List.of("alex"), real.players("A"));

        join("Steve", Rank.PLAYER);
        final PlayerMock admin = join("Admin", Rank.ADMIN);
        final PlayerMock hidden = join("Hidden", Rank.PLAYER);
        admin.setOp(true);
        admin.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 100, 0));
        // MockBukkit has no tab list, so the viewer decides who is listed for them
        final Player viewer = mock(Player.class);
        when(viewer.isListed(any())).thenAnswer(call -> call.getArgument(0) != hidden);
        assertEquals(List.of("alex", "Steve", "Zed"), real.visiblePlayers(viewer, ""));
        assertEquals(List.of("alex", "Hidden", "Steve", "Zed"), real.visiblePlayers(server.getConsoleSender(), ""),
                "an invisible op is hidden even from the console");
        assertEquals(List.of("Steve"), real.visiblePlayers(viewer, "s"));

        when(labels.labelsByServer()).thenThrow(new IOException("down"));
        real.refresh();
        eventually(() -> assertEquals(2, Mockito.mockingDetails(labels).getInvocations().size()));
        assertEquals(List.of("Clans-1", "clans-2"), real.labels("cl"), "the last fetch is kept");
    }

    @Test
    @DisplayName("Core reload reloads every part and says so, and publishing the manifest tells admins and publishes")
    void coreCommand() {
        final CoreCommandLoader loader = mock(CoreCommandLoader.class);
        final TipManager tips = mock(TipManager.class);
        final ResourcePackService packs = mock(ResourcePackService.class);
        final SchematicService schematics = mock(SchematicService.class);
        final RuleManager rules = mock(RuleManager.class);
        final CoreCommand.ReloadCommand reload = new CoreCommand.ReloadCommand(core, loader, tips, packs, schematics, rules);
        final ManifestPublisher publisher = mock(ManifestPublisher.class);
        final CoreCommand.PublishManifestCommand publish = new CoreCommand.PublishManifestCommand(publisher, clientManager);
        final CoreCommand command = new CoreCommand(reload, publish);
        final PlayerMock admin = join("Admin", Rank.ADMIN);

        command.execute(admin, client(admin));
        command.execute(server.getConsoleSender(), new String[0]);
        assertEquals(List.of(reload, publish), command.getSubCommands());
        assertEquals(Rank.ADMIN, command.getRequiredRank());

        reload.execute(admin, client(admin));
        verify(core).reload();
        verify(loader).reload(core.getClass().getPackageName());
        verify(tips).reloadTips(core);
        verify(packs).reload();
        verify(rules).reload(core);
        verify(schematics).clearCache();
        assertEquals(List.of("core.command.core.reload.success"), keys(admin));

        publish.execute(admin, client(admin));
        verify(publisher).publish();
        verify(clientManager).sendMessageToRank(eq("Core"), any(Component.class), eq(Rank.ADMIN));
        assertEquals(Rank.ADMIN, reload.getRequiredRank());
        assertEquals(Rank.ADMIN, publish.getRequiredRank());
    }

    private ServerMessage broadcast() {
        final ArgumentCaptor<ServerMessage> sent = ArgumentCaptor.forClass(ServerMessage.class);
        verify(crossServer, Mockito.atLeastOnce()).broadcast(sent.capture());
        return sent.getValue();
    }

    private Client elsewhere(String name) {
        final String id = UUID.randomUUID().toString();
        final Client client = new Client(9, new Gamer(9, id), id, name, Rank.PLAYER);
        offline.put(name.toLowerCase(), client);
        return client;
    }

    private static PlayerWhereabouts whereabouts(String name, String server) {
        return new PlayerWhereabouts(UUID.randomUUID(), name, "proxy-1", server);
    }

    /** Some replies are sent off the main thread, so they are waited for, up to five seconds. */
    private static void eventually(Runnable assertion) {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (true) {
            try {
                assertion.run();
                return;
            } catch (AssertionError | RuntimeException e) {
                if (System.currentTimeMillis() > deadline) {
                    throw e;
                }
                Thread.onSpinWait();
            }
        }
    }

    private Optional<Client> stored(UUID id) {
        return Optional.ofNullable(clients.get(id));
    }

    private Optional<Client> storedOffline(UUID id) {
        return Optional.ofNullable(clients.get(id))
                .or(() -> offline.values().stream().filter(c -> c.getUniqueId().equals(id)).findFirst());
    }

    private Optional<Client> named(String name) {
        return clients.values().stream().filter(c -> c.getName().equalsIgnoreCase(name)).findFirst()
                .or(() -> Optional.ofNullable(offline.get(name.toLowerCase())));
    }

    private PlayerMock join(String name, Rank rank) {
        final PlayerMock player = server.addPlayer(name);
        final String id = player.getUniqueId().toString();
        clients.put(player.getUniqueId(), new Client(1, new Gamer(1, id), id, name, rank));
        return player;
    }

    private Client client(PlayerMock player) {
        return clients.get(player.getUniqueId());
    }

    private static List<String> keys(PlayerMock player) {
        final List<String> keys = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            final String key = key(message);
            if (key != null) {
                keys.add(key);
            }
        }
        return keys;
    }

    private static String key(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = key(child);
            if (key != null) {
                return key;
            }
        }
        return null;
    }
}
