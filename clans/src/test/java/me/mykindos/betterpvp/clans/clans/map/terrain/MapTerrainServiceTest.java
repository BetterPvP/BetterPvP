package me.mykindos.betterpvp.clans.clans.map.terrain;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.map.MapColorBlender;
import me.mykindos.betterpvp.clans.clans.map.MapConfig;
import me.mykindos.betterpvp.clans.clans.map.MapZoneStyleRegistry;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pins what MapTerrainService does: sampling columns from block changes, de-duplicating them, and the disk format. */
@DisplayName("Map terrain")
class MapTerrainServiceTest {

    private static final int RADIUS = 16;
    private static final int SURFACE = 64;
    private static final int STONE_COLOUR = 11;

    @TempDir
    Path folder;

    private final List<Runnable> queueDrains = new ArrayList<>();
    private Field serverField;
    private Object previousServer;
    private Clans clans;
    private TypedConfig<MapConfig> config;
    private World world;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void start() throws ReflectiveOperationException {
        world = world("terrain", folder.toFile());

        // The service's worker thread reaches Bukkit too, which a static mock would not cover
        final Server server = mock(Server.class);
        final BukkitScheduler scheduler = mock(BukkitScheduler.class);
        doAnswer(call -> {
            if (call.<Long>getArgument(3) == 1L) {
                queueDrains.add(call.getArgument(1));
            }
            return null;
        }).when(scheduler).runTaskTimer(any(), any(Runnable.class), anyLong(), anyLong());
        when(server.getScheduler()).thenReturn(scheduler);
        when(server.getWorld("terrain")).thenReturn(world);
        serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        previousServer = serverField.get(null);
        serverField.set(null, server);

        clans = mock(Clans.class);
        when(clans.isEnabled()).thenReturn(true);
        config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new MapConfig(true, 1, "CASCADE", "#3a6a9a", true, true, RADIUS, 64));
    }

    @AfterEach
    void stop() throws IllegalAccessException {
        serverField.set(null, previousServer);
    }

    @Test
    @DisplayName("a block placed in a prepared world samples its column's surface colour and height")
    void samplesAColumn() throws InterruptedException {
        final MapTerrainService terrain = service();
        terrain.prepare(world);
        awaitGeneration(terrain, 1);

        terrain.onBlockPlace(placedAt(world, 3, 5));
        drainQueues(terrain);

        final MapTerrainCache cache = terrain.cache(world);
        assertNotNull(cache);
        assertTrue(cache.hasColumn(3, 5));
        assertFalse(cache.hasColumn(4, 5));
        final int index = (3 + RADIUS) * (RADIUS * 2 + 1) + (5 + RADIUS);
        assertEquals(STONE_COLOUR, cache.colorArray()[index] & 0xFF);
        assertEquals(SURFACE, cache.heightArray()[index]);
    }

    @Test
    @DisplayName("a burst of changes in one column samples it once, and a world that isn't prepared is ignored")
    void deduplicates() throws InterruptedException {
        final MapTerrainService terrain = service();
        terrain.prepare(world);
        awaitGeneration(terrain, 1);

        for (int i = 0; i < 1000; i++) {
            terrain.onBlockPlace(placedAt(world, 3, 5));
        }
        terrain.onBlockPlace(placedAt(world, 7, 7));
        final World elsewhere = world("elsewhere", folder.resolve("elsewhere").toFile());
        terrain.onBlockPlace(placedAt(elsewhere, 3, 5));
        drainQueues(terrain);

        verify(world, times(1)).getHighestBlockAt(3, 5, HeightMap.WORLD_SURFACE);
        verify(world, times(1)).getHighestBlockAt(7, 7, HeightMap.WORLD_SURFACE);
        verify(elsewhere, never()).getHighestBlockAt(anyInt(), anyInt(), any(HeightMap.class));
    }

    @Test
    @DisplayName("terrain saved on shutdown loads back the same in a new service")
    void saveAndLoad() throws InterruptedException {
        final MapTerrainService first = service();
        first.prepare(world);
        awaitGeneration(first, 1);
        first.onBlockPlace(placedAt(world, 3, 5));
        first.onBlockPlace(placedAt(world, -2, 9));
        drainQueues(first);
        final MapTerrainCache saved = first.cache(world);
        first.shutdown();
        assertTrue(new File(new File(folder.toFile(), "data"), "bpvp_map.dat").isFile());

        queueDrains.clear();
        final MapTerrainService second = service();
        second.prepare(world);
        awaitGeneration(second, 1);

        final MapTerrainCache loaded = second.cache(world);
        assertNotNull(loaded);
        assertTrue(loaded.hasColumn(3, 5));
        assertTrue(loaded.hasColumn(-2, 9));
        assertArrayEquals(saved.colorArray(), loaded.colorArray());
        assertArrayEquals(saved.heightArray(), loaded.heightArray());
        second.shutdown();
    }

    private MapTerrainService service() {
        // The real colour table reads Paper's block registry, which a plugin's test classpath can't bootstrap
        return new MapTerrainService(clans, mock(ZoneManager.class), mock(MapZoneStyleRegistry.class),
                mock(MapColorBlender.class), config, material -> material == Material.STONE ? STONE_COLOUR : 0);
    }

    private void drainQueues(MapTerrainService terrain) throws InterruptedException {
        final int before = terrain.getGeneration(world.getName());
        queueDrains.getLast().run();
        awaitGeneration(terrain, before + 1);
    }

    private void awaitGeneration(MapTerrainService terrain, int generation) throws InterruptedException {
        final long deadline = System.currentTimeMillis() + 5000;
        while (terrain.getGeneration(world.getName()) < generation) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("the terrain worker never reached generation " + generation);
            }
            Thread.sleep(10);
        }
    }

    private static World world(String name, File folder) {
        final World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        when(world.getWorldFolder()).thenReturn(folder);
        when(world.getMinHeight()).thenReturn(0);
        when(world.getMaxHeight()).thenReturn(256);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.getPlayers()).thenReturn(List.of(mock(Player.class)));
        when(world.getHighestBlockAt(anyInt(), anyInt(), eq(HeightMap.WORLD_SURFACE)))
                .thenAnswer(call -> block(world, call.getArgument(0), SURFACE, call.getArgument(1)));
        when(world.getBlockAt(anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> block(world, call.getArgument(0), call.getArgument(1), call.getArgument(2)));
        return world;
    }

    private static Block block(World world, int x, int y, int z) {
        final Block block = mock(Block.class);
        when(block.getWorld()).thenReturn(world);
        when(block.getX()).thenReturn(x);
        when(block.getY()).thenReturn(y);
        when(block.getZ()).thenReturn(z);
        when(block.getType()).thenReturn(Material.STONE);
        return block;
    }

    private static BlockPlaceEvent placedAt(World world, int x, int z) {
        final BlockPlaceEvent event = mock(BlockPlaceEvent.class);
        final Block block = block(world, x, SURFACE, z);
        when(event.getBlock()).thenReturn(block);
        return event;
    }
}
