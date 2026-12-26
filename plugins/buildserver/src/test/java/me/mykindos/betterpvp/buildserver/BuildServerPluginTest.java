package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.network.protocol.ServerKicks;
import me.mykindos.betterpvp.structure.SchematicFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.helpers.NOPLogger;

@DisplayName("The build server")
class BuildServerPluginTest {

    private static final long MINUTE = 60 * 20L;

    @TempDir
    private Path folder;
    private final AtomicBoolean stopped = new AtomicBoolean();
    /** Calls to Agones and world saves, in order. */
    private final List<String> calls = new CopyOnWriteArrayList<>();
    private final List<Component> kicks = new ArrayList<>();
    private ServerMock server;
    private BuildServerPlugin plugin;

    @BeforeEach
    void boot() {
        server = MockBukkit.mock(new ServerMock() {
            @Override
            public void shutdown() {
                stopped.set(true);
            }

            /** MockBukkit's own worlds can't be saved. */
            @Override
            public World createWorld(WorldCreator creator) {
                final WorldMock world = new WorldMock(creator) {
                    @Override
                    public void save(boolean flush) {
                        calls.add("save");
                    }

                    @Override
                    public Path getWorldPath() {
                        return folder.resolve(creator.key().getNamespace()).resolve(creator.key().getKey());
                    }
                };
                addWorld(world);
                return world;
            }
        });
        BuildsTest.StoredPlugin.startGolem();
        plugin = MockBukkit.loadWith(TextPlugin.class, TextPlugin.class.getResourceAsStream("/paper-plugin.yml"));
        // MockBukkit only does this for a plugin it finds by its class
        plugin.getDescription().getPermissions().forEach(server.getPluginManager()::addPermission);
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    /** The permission is there before the join, as a permission plugin has it. */
    private PlayerMock join(String name, boolean builder) {
        final PlayerMock player = new PlayerMock(server, name) {
            @Override
            public void kick(Component reason, PlayerKickEvent.Cause cause) {
                kicks.add(reason);
            }
        };
        player.addAttachment(plugin, Builders.PERMISSION, builder);
        server.addPlayer(player);
        return player;
    }

    @Test
    @DisplayName("a builder arrives in creative")
    void builderBuilds() {
        assertEquals(GameMode.CREATIVE, join("Mira", true).getGameMode());
    }

    @Test
    @DisplayName("someone who was sent only looks around, operators included")
    void visitorLooks() {
        assertEquals(GameMode.SPECTATOR, join("Guest", false).getGameMode());

        final PlayerMock operator = server.addPlayer("Operator");
        operator.setOp(true);
        assertFalse(Builders.isBuilder(operator));
    }

    @Test
    @DisplayName("the lobby is empty apart from the platform people stand on")
    void lobby() {
        final var lobby = server.getWorld(Lobby.WORLD);
        assertEquals(Material.SMOOTH_STONE, lobby.getBlockAt(0, 64, 0).getType());
        assertEquals(Material.AIR, lobby.getBlockAt(20, 64, 20).getType());
    }

    @Test
    @DisplayName("a builder who falls out of the lobby comes back to it")
    void respawnsInTheLobby() {
        final PlayerMock builder = join("Mira", true);
        builder.setHealth(0);
        builder.respawn();
        assertEquals(Lobby.WORLD, builder.getWorld().getName());
    }

    @Test
    @DisplayName("it stops ten minutes after the last builder leaves")
    void stopsWhenIdle() {
        final PlayerMock builder = join("Mira", true);
        server.getScheduler().performTicks(30 * MINUTE);
        assertFalse(stopped.get());

        builder.disconnect();
        server.getScheduler().performTicks(9 * MINUTE);
        assertFalse(stopped.get());
        server.getScheduler().performTicks(MINUTE);
        assertTrue(stopped.get());
    }

    @Test
    @DisplayName("a builder who comes back in time keeps it on, and the wait starts over")
    void builderCancelsTheStop() {
        server.getScheduler().performTicks(9 * MINUTE);
        final PlayerMock builder = join("Mira", true);
        server.getScheduler().performTicks(5 * MINUTE);
        builder.disconnect();
        server.getScheduler().performTicks(9 * MINUTE);
        assertFalse(stopped.get());
    }

    @Test
    @DisplayName("visitors do not keep it on")
    void visitorsDoNotCount() {
        join("Guest", false);
        server.getScheduler().performTicks(10 * MINUTE);
        assertTrue(stopped.get());
    }

    @Test
    @DisplayName("the wait is configurable")
    void configurable() {
        plugin.getConfig().set("idle-minutes", 2);
        server.getScheduler().performTicks(2 * MINUTE);
        assertTrue(stopped.get());
    }

    @Test
    @DisplayName("when it stops, everyone is kicked in the way that has the proxy move them on")
    void handsPlayersBack() {
        join("Mira", true);
        join("Guest", false);

        server.getPluginManager().disablePlugin(plugin);

        final Component closing = Component.translatable(ServerKicks.CLOSING);
        assertEquals(List.of(closing, closing), kicks);
    }

    @Test
    @DisplayName("Agones hears when it is ready, and that it is done once the builds are saved")
    void reportsToAgones() throws IOException {
        final HttpServer sidecar = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        sidecar.createContext("/", exchange -> {
            calls.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        sidecar.start();
        try {
            final AgonesSidecar agones = new AgonesSidecar(String.valueOf(sidecar.getAddress().getPort()), NOPLogger.NOP_LOGGER);
            agones.ready().join();
            final BuildStore store = new FolderStore(Files.createDirectory(folder.resolve("store")));
            final AssetStore assets = new FolderAssets(folder);
            final LivePlaces live = new LivePlaces(plugin, assets);
            final Builds builds = new Builds(plugin, new Lobby(plugin), store, live, new StructureWorlds(plugin, assets, live, new TextFormat(), new PlotReader()));
            builds.create("castle", null);
            server.getScheduler().performTicks(10);
            calls.removeIf("save"::equals);
            new ServerLifecycle(plugin, agones, new Autosave(plugin, builds, new LastPlaces(plugin, store, new BuildRecords()), store,
                    new UploadLibrary(plugin, store), new Publisher(plugin, builds, store, assets, live, null, null))).close();
        } finally {
            sidecar.stop(0);
        }
        assertEquals(List.of("POST /ready", "save", "POST /shutdown"), calls);
    }

    @Test
    @DisplayName("autocomplete leaves out the commands under a plugin's name")
    void hidesNamespacedCommands() {
        final List<String> commands = new ArrayList<>(List.of("builds", "buildserver:builds", "worldedit:wand"));
        new PlayerCommandSendEvent(join("Mira", true), commands).callEvent();
        assertEquals(List.of("builds"), commands);
    }

    @Test
    @DisplayName("a builder's mod is told which buttons to show, and a visitor's hears nothing")
    void answersTheMod() {
        final List<Object> sent = new ArrayList<>();
        final PlayerMock builder = joinWithMod("Mira", true, sent);
        sayHello(builder);
        assertEquals(new Buttons(List.of(
                new Buttons.Button(Press.EDIT_HERE, "minecraft:brush", "Edit here"),
                new Buttons.Button(Press.BUILDS, "minecraft:grass_block", "Builds"),
                new Buttons.Button(Press.UPLOADS, "minecraft:chest", "Uploads"),
                new Buttons.Button(Press.LEAVE, "minecraft:oak_door", "Leave"))), sent.getLast());

        sent.clear();
        sayHello(joinWithMod("Guest", false, sent));
        assertEquals(List.of(), sent);
    }

    private PlayerMock joinWithMod(String name, boolean builder, List<Object> sent) {
        final PlayerMock player = new PlayerMock(server, name) {
            @Override
            public void sendPluginMessage(Plugin source, String channel, byte[] message) {
                sent.add(BuildModCodec.decode(message).orElseThrow());
            }
        };
        player.addAttachment(plugin, Builders.PERMISSION, builder);
        server.addPlayer(player);
        return player;
    }

    private void sayHello(PlayerMock player) {
        server.getMessenger().dispatchIncomingMessage(player, BuildModCodec.CHANNEL,
                BuildModCodec.encode(new Hello(Hello.PROTOCOL)));
    }

    public static class TextPlugin extends BuildServerPlugin {

        /** Mapper isn't there. */
        @Override
        void offerDatapointTags() {
        }

        @Override
        SchematicFormat createStructureFormat() {
            return new TextFormat();
        }
    }
}
