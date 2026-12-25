package me.mykindos.betterpvp.core.world;

import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.TreeType;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Item;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The world rules")
class WorldRulesTest {

    @TempDir
    Path folder;

    private ServerMock server;
    private WorldMock main;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock(new LevelServer(folder));
        main = server.addSimpleWorld(BPvPWorld.MAIN_WORLD_NAME);
        main.setSpawnLocation(100, 70, -50);
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Nested
    @DisplayName("hunger")
    class Hunger {

        // A Core that isn't enabled runs its tasks straight away
        private final Core core = mock(Core.class);

        @Test
        @DisplayName("with hunger off, food never drops, and joining or respawning fills the bar with no saturation")
        void off() {
            final HungerListener listener = new HungerListener(core, FixedConfig.of(new WorldConfig(false, false, 20)));
            player.setFoodLevel(5);
            player.setSaturation(4);

            final FoodLevelChangeEvent hungry = new FoodLevelChangeEvent(player, 4);
            listener.onFoodLevelChange(hungry);
            assertTrue(hungry.isCancelled());

            listener.onJoin(new PlayerJoinEvent(player, "joined"));
            assertEquals(20, player.getFoodLevel());
            assertEquals(0f, player.getSaturation());

            player.setFoodLevel(3);
            final PlayerRespawnEvent respawn = mock(PlayerRespawnEvent.class);
            when(respawn.getPlayer()).thenReturn(player);
            listener.onRespawn(respawn);
            assertEquals(20, player.getFoodLevel());
        }

        @Test
        @DisplayName("with hunger on, nothing is touched")
        void on() {
            final HungerListener listener = new HungerListener(core, FixedConfig.of(new WorldConfig(true, false, 20)));
            player.setFoodLevel(5);

            final FoodLevelChangeEvent hungry = new FoodLevelChangeEvent(player, 4);
            listener.onFoodLevelChange(hungry);
            listener.onJoin(new PlayerJoinEvent(player, "joined"));
            final PlayerRespawnEvent respawn = mock(PlayerRespawnEvent.class);
            when(respawn.getPlayer()).thenReturn(player);
            listener.onRespawn(respawn);

            assertFalse(hungry.isCancelled());
            assertEquals(5, player.getFoodLevel());
        }
    }

    @Test
    @DisplayName("with weather off, rain never starts but can always stop")
    void weather() {
        final WeatherListener off = new WeatherListener(FixedConfig.of(new WorldConfig(false, false, 20)));
        final WeatherChangeEvent rain = new WeatherChangeEvent(main, true);
        final WeatherChangeEvent clear = new WeatherChangeEvent(main, false);
        off.onWeatherChangeEvent(rain);
        off.onWeatherChangeEvent(clear);
        assertTrue(rain.isCancelled());
        assertFalse(clear.isCancelled());

        final WeatherChangeEvent allowed = new WeatherChangeEvent(main, true);
        new WeatherListener(FixedConfig.of(new WorldConfig(false, true, 20))).onWeatherChangeEvent(allowed);
        assertFalse(allowed.isCancelled());
    }

    @Nested
    @DisplayName("spawn points")
    class Spawns {

        private final Core core = mock(Core.class);
        private final WorldHandler handler = new WorldHandler(core);

        @Test
        @DisplayName("with no spawn points the main world's spawn is used")
        void fallsBackToTheMainWorld() {
            when(core.getConfig()).thenReturn(new ExtendedYamlConfiguration());
            handler.loadSpawnLocations();

            final Location spawn = handler.getSpawnLocation();
            assertSame(main, spawn.getWorld());
            assertEquals(100, spawn.getBlockX());
            assertEquals(-50, spawn.getBlockZ());
        }

        @Test
        @DisplayName("a spawn point in a world this server doesn't have is left out, and its default world is used")
        void skipsSpawnPointsOfOtherServers() {
            final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
            config.set("spawns.elsewhere", "(another_map, 10.5, 64.0, -20.5)");
            when(core.getConfig()).thenReturn(config);

            handler.loadSpawnLocations();

            assertTrue(handler.getSpawnLocations().isEmpty());
            assertSame(main, handler.getSpawnLocation().getWorld());
        }

        @Test
        @DisplayName("configured spawn points are loaded with their facing, and one of them is picked")
        void loadsSpawnPoints() {
            final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
            config.set("spawns.north", "(world, 10.5, 64.0, -20.5, 90.0, 0.0)");
            config.set("spawns.south", "(world, 10.5, 64.0, 20.5)");
            when(core.getConfig()).thenReturn(config);

            handler.loadSpawnLocations();

            final Location north = handler.getSpawnLocations().get("north");
            assertSame(main, north.getWorld());
            assertEquals(-20.5, north.getZ());
            assertEquals(90f, north.getYaw());
            assertEquals(2, handler.getSpawnLocations().size());
            assertTrue(handler.getSpawnLocations().containsValue(handler.getSpawnLocation()));
        }

        @Test
        @DisplayName("a player new to the server starts at the spawn, unless something else places them")
        void newPlayersStartAtSpawn() throws Exception {
            when(core.getConfig()).thenReturn(new ExtendedYamlConfiguration());
            handler.loadSpawnLocations();
            // The listener's constructor tunes the real server, which tests don't have
            final CoreWorldListener listener = mock(CoreWorldListener.class, CALLS_REAL_METHODS);
            final Field worldHandler = CoreWorldListener.class.getDeclaredField("worldHandler");
            worldHandler.setAccessible(true);
            worldHandler.set(listener, handler);
            final Plugin plugin = MockBukkit.createMockPlugin();
            server.getPluginManager().registerEvents(listener, plugin);
            final Location elsewhere = new Location(main, 1, 2, 3);

            assertEquals(handler.getSpawnLocation(), login(elsewhere, true));
            assertEquals(elsewhere, login(elsewhere, false));

            final Location site = new Location(main, 0, 51, 0);
            server.getPluginManager().registerEvent(AsyncPlayerSpawnLocationEvent.class, mock(Listener.class),
                    EventPriority.NORMAL, (ignored, event) -> ((AsyncPlayerSpawnLocationEvent) event).setSpawnLocation(site), plugin);
            assertEquals(site, login(elsewhere, true));
        }

        private Location login(Location stored, boolean newPlayer) {
            final AsyncPlayerSpawnLocationEvent event = new AsyncPlayerSpawnLocationEvent(
                    mock(PlayerConfigurationConnection.class), stored, newPlayer);
            CompletableFuture.runAsync(event::callEvent).join();
            return event.getSpawnLocation();
        }

        @Test
        @DisplayName("reloading replaces the old spawn points")
        void reloadReplaces() {
            final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
            config.set("spawns.old", "(world, 1.0, 64.0, 1.0)");
            when(core.getConfig()).thenReturn(config);
            handler.loadSpawnLocations();

            when(core.getConfig()).thenReturn(new ExtendedYamlConfiguration());
            handler.loadSpawnLocations();

            assertTrue(handler.getSpawnLocations().isEmpty());
        }

        @Test
        @DisplayName("loaded worlds are listed first")
        void listsLoadedWorldsFirst() throws IOException {
            server.addSimpleWorld("arena");
            // A world stored on disk but not loaded, under the main level's dimensions folder
            Files.createDirectories(folder.resolve("world/dimensions/minecraft/old_map/region"));

            final List<BPvPWorld> worlds = new ArrayList<>(handler.getWorlds());

            assertEquals(List.of("arena", BPvPWorld.MAIN_WORLD_NAME, "old_map"),
                    worlds.stream().map(BPvPWorld::getName).toList());
            assertEquals(List.of(true, true, false), worlds.stream().map(BPvPWorld::isLoaded).toList());
        }
    }

    @Nested
    @DisplayName("growth and props")
    class Growth {

        // The listener's constructor tunes the real server, which tests don't have, and these rules don't need it
        private final CoreWorldListener listener = mock(CoreWorldListener.class, CALLS_REAL_METHODS);

        @Test
        @DisplayName("big trees and huge mushrooms never grow")
        void bigTrees() {
            final StructureGrowEvent grow = grow(TreeType.MEGA_REDWOOD, main.getBlockAt(0, 64, 0));

            listener.onTreeGrow(grow);

            verify(grow).setCancelled(true);
        }

        @Test
        @DisplayName("a small tree grows, unless a log stands right beside its sapling")
        void smallTrees() {
            final StructureGrowEvent alone = grow(TreeType.TREE, main.getBlockAt(10, 64, 10));
            listener.onTreeGrow(alone);
            verify(alone, never()).setCancelled(true);

            main.getBlockAt(21, 64, 20).setType(Material.OAK_LOG);
            final StructureGrowEvent crowded = grow(TreeType.TREE, main.getBlockAt(20, 64, 20));
            listener.onTreeGrow(crowded);
            verify(crowded).setCancelled(true);
        }

        @Test
        @DisplayName("cherry saplings never drop, other items do")
        void cherrySaplings() {
            final ItemSpawnEvent sapling = spawn(Material.CHERRY_SAPLING);
            final ItemSpawnEvent oak = spawn(Material.OAK_SAPLING);

            listener.onSaplingDrop(sapling);
            listener.onSaplingDrop(oak);

            verify(sapling).setCancelled(true);
            verify(oak, never()).setCancelled(true);
        }

        @Test
        @DisplayName("an invisible armour stand can't be used, a visible one can")
        void armourStands() {
            final ArmorStand hidden = main.spawn(new Location(main, 0, 64, 0), ArmorStand.class);
            hidden.setInvisible(true);
            final ArmorStand shown = main.spawn(new Location(main, 2, 64, 0), ArmorStand.class);

            final PlayerInteractEntityEvent useHidden = new PlayerInteractEntityEvent(player, hidden);
            final PlayerInteractEntityEvent useShown = new PlayerInteractEntityEvent(player, shown);
            listener.onInteractInvisArmorStand(useHidden);
            listener.onInteractInvisArmorStand(useShown);

            assertTrue(useHidden.isCancelled());
            assertFalse(useShown.isCancelled());
        }

        private StructureGrowEvent grow(TreeType species, Block sapling) {
            final BlockState state = mock(BlockState.class);
            when(state.getBlock()).thenReturn(sapling);
            final StructureGrowEvent grow = mock(StructureGrowEvent.class);
            when(grow.getSpecies()).thenReturn(species);
            when(grow.getBlocks()).thenReturn(List.of(state));
            return grow;
        }

        private ItemSpawnEvent spawn(Material material) {
            final Item item = mock(Item.class);
            when(item.getItemStack()).thenReturn(new ItemStack(material));
            final ItemSpawnEvent spawn = mock(ItemSpawnEvent.class);
            when(spawn.getEntity()).thenReturn(item);
            return spawn;
        }
    }

    /** A server whose main level sits in a test folder, as MockBukkit has none. */
    private static final class LevelServer extends ServerMock {

        private final Path folder;

        private LevelServer(Path folder) {
            this.folder = folder;
        }

        @Override
        public @NotNull Path getLevelDirectory() {
            return folder.resolve("world");
        }

        @Override
        public @NotNull File getWorldContainer() {
            return folder.toFile();
        }
    }
}
