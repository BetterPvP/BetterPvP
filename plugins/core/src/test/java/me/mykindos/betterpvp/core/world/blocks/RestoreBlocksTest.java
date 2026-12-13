package me.mykindos.betterpvp.core.world.blocks;

import me.mykindos.betterpvp.core.Core;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Temporary blocks put back what was there when they expire. While they stand they can't be broken, pushed, made to
 * fall or fade, and water stops at them. A later request on the same block can only keep it longer, unless forced.
 */
class RestoreBlocksTest {

    private MockedStatic<JavaPlugin> plugins;
    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private WorldBlockHandler handler;
    private RestoreBlockListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("restore");
        player = server.addPlayer();
        final Core core = mock(Core.class);
        // A restored block updates its neighbours through the plugin it looks up, and a mocked one runs that at once
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        handler = new WorldBlockHandler(core);
        listener = new RestoreBlockListener(handler);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    void aRestoreBlockStandsUntilItExpiresThenPutsBackWhatWasThere() {
        final Block block = world.getBlockAt(0, 64, 0);
        block.setType(Material.GRASS_BLOCK);

        handler.addRestoreBlock(block, Material.ICE, 60_000);
        assertEquals(Material.ICE, block.getType());
        assertTrue(handler.isRestoreBlock(block));

        listener.processBlocks();
        assertEquals(Material.ICE, block.getType(), "not expired yet");

        handler.getRestoreBlock(block).orElseThrow().setExpire(0);
        listener.processBlocks();
        assertEquals(Material.GRASS_BLOCK, block.getType());
        assertFalse(handler.isRestoreBlock(block));
    }

    @Test
    void aCancelledPlacementLeavesTheBlockAlone() {
        final Block block = world.getBlockAt(1, 64, 0);
        block.setType(Material.STONE);
        // A mocked listener, as an anonymous one in this package would count as one of the feature's listeners
        server.getPluginManager().registerEvent(RestoreBlockPlaceEvent.class, mock(Listener.class),
                EventPriority.NORMAL, (listener, event) -> ((RestoreBlockPlaceEvent) event).setCancelled(true),
                MockBukkit.createMockPlugin());

        assertNull(handler.addRestoreBlock(null, block, Material.ICE, 1000, true));
        assertEquals(Material.STONE, block.getType());
    }

    @Test
    void askingAgainKeepsTheLaterExpiryUnlessForced() {
        final Block block = world.getBlockAt(2, 64, 0);
        final Zombie summoner = world.spawn(block.getLocation().add(0, 2, 0), Zombie.class);
        final RestoreBlock first = handler.addRestoreBlock(null, block, Material.ICE, 60_000, true);
        final long expiry = first.getExpire();

        assertSame(first, handler.addRestoreBlock(summoner, block, Material.ICE, 1_000, false));
        assertEquals(expiry, first.getExpire(), "a shorter request doesn't shorten it");
        assertSame(summoner, first.getSummoner());

        handler.addRestoreBlock(null, block, Material.ICE, 1_000, true);
        assertTrue(first.getExpire() < expiry, "a forced request replaces it");
    }

    @Test
    void anAirRestoreTakesTheMaterialOfALaterRequest() {
        final Block block = world.getBlockAt(3, 64, 0);
        block.setType(Material.STONE);
        final RestoreBlock hole = handler.addRestoreBlock(null, block, Material.AIR, 10_000, true);

        handler.addRestoreBlock(null, block, Material.ICE, 10_000, true);

        assertEquals(Material.ICE, hole.getNewMaterial());
        assertEquals(Material.ICE, block.getType());
    }

    @Test
    void coveringWaterAlsoClearsWhatFloatsOnIt() {
        final Block water = world.getBlockAt(4, 64, 0);
        water.setType(Material.WATER);
        final Block above = water.getRelative(BlockFace.UP);
        above.setType(Material.LILY_PAD);

        handler.addRestoreBlock(water, Material.ICE, 10_000);

        assertEquals(Material.AIR, above.getType());
        assertTrue(handler.isRestoreBlock(above));
    }

    @Test
    void labelsFindABlockAndASummonersBlocks() {
        final Zombie summoner = world.spawn(world.getSpawnLocation(), Zombie.class);
        final Block walled = world.getBlockAt(5, 64, 0);
        final Block other = world.getBlockAt(6, 64, 0);
        handler.addRestoreBlock(summoner, walled, Material.STONE, 10_000, true, "Wall");
        handler.addRestoreBlock(summoner, other, Material.STONE, 10_000, true);

        assertTrue(handler.isRestoreBlock(walled, "wall"));
        assertFalse(handler.isRestoreBlock(other, "wall"));
        assertFalse(handler.isRestoreBlock(world.getBlockAt(9, 9, 9), "wall"));
        assertEquals(List.of(handler.getRestoreBlock(walled).orElseThrow()),
                handler.getRestoreBlocks(summoner, "Wall"));
    }

    @Test
    void aScheduledRestoreBlockAppearsOnceItsDelayPasses() {
        final Block block = world.getBlockAt(7, 64, 0);

        handler.scheduleRestoreBlock(block, Material.ICE, 0, 10_000);
        assertFalse(handler.isRestoreBlock(block));

        listener.processBlocks();
        assertTrue(handler.isRestoreBlock(block));
        assertTrue(handler.getScheduledBlocks().isEmpty());
    }

    @Test
    void aRestoreBlockCannotBeBrokenUnlessItsStrategyAllows() {
        final Block block = world.getBlockAt(8, 64, 0);
        handler.addRestoreBlock(block, Material.ICE, 10_000);

        final BlockBreakEvent locked = new BlockBreakEvent(block, player);
        listener.onBlock(locked);
        assertTrue(locked.isCancelled());

        handler.getRestoreBlock(block).orElseThrow().setDestroyStrategy(DestroyStrategy.BREAKABLE);
        final BlockBreakEvent allowed = new BlockBreakEvent(block, player);
        listener.onBlock(allowed);
        assertFalse(allowed.isCancelled());
        assertFalse(allowed.isDropItems());
        assertFalse(handler.isRestoreBlock(block), "breaking it ends the restore");

        final BlockBreakEvent ordinary = new BlockBreakEvent(world.getBlockAt(8, 70, 0), player);
        listener.onBlock(ordinary);
        assertFalse(ordinary.isCancelled());
    }

    @Test
    void restoreBlocksCannotBePushedPulledDroppedOrFaded() {
        final Block block = world.getBlockAt(10, 64, 0);
        handler.addRestoreBlock(block, Material.SAND, 10_000);
        final Block piston = world.getBlockAt(9, 64, 0);

        final BlockPistonExtendEvent push = new BlockPistonExtendEvent(piston, List.of(block), BlockFace.EAST);
        final BlockPistonRetractEvent pull = new BlockPistonRetractEvent(piston, List.of(block), BlockFace.WEST);
        final EntityChangeBlockEvent fall = new EntityChangeBlockEvent(player, block, Material.AIR.createBlockData());
        final BlockFadeEvent fade = new BlockFadeEvent(block, block.getState());
        listener.onRestoreBlockExtend(push);
        listener.onRestoreBlockRetract(pull);
        listener.onFallingBlockSpawn(fall);
        listener.onStateChange(fade);

        assertTrue(push.isCancelled());
        assertTrue(pull.isCancelled());
        assertTrue(fall.isCancelled());
        assertTrue(fade.isCancelled());

        final BlockPistonExtendEvent free = new BlockPistonExtendEvent(piston, List.of(world.getBlockAt(0, 90, 0)),
                BlockFace.EAST);
        listener.onRestoreBlockExtend(free);
        assertFalse(free.isCancelled());
    }

    @Test
    void waterStopsAtARestoreBlock() {
        final Block water = world.getBlockAt(12, 64, 0);
        water.setType(Material.WATER);
        final Block wall = water.getRelative(BlockFace.EAST);
        handler.addRestoreBlock(wall, Material.ICE, 10_000);
        final Block open = world.getBlockAt(20, 64, 0);
        open.setType(Material.WATER);

        final BlockFromToEvent blocked = new BlockFromToEvent(water, BlockFace.EAST);
        final BlockFromToEvent free = new BlockFromToEvent(open, BlockFace.EAST);
        listener.onPhysics(blocked);
        listener.onPhysics(free);
        listener.onPhysics(new BlockFromToEvent(world.getBlockAt(30, 64, 0), BlockFace.EAST));

        assertTrue(blocked.isCancelled());
        assertFalse(free.isCancelled());

        // Once the wall goes, the water held back by it is let go, and an unloaded world forgets it
        handler.getRestoreBlock(wall).orElseThrow().setExpire(0);
        listener.processBlocks();
        assertFalse(handler.isRestoreBlock(wall));
        listener.onWorldUnload(new WorldUnloadEvent(world));
    }

    @Test
    void aRestoredBlockAlreadyPutBackIsDropped() {
        final Block block = world.getBlockAt(14, 64, 0);
        handler.addRestoreBlock(block, Material.ICE, 10_000);
        handler.getRestoreBlock(block).orElseThrow().setRestored(true);

        listener.processBlocks();

        assertFalse(handler.isRestoreBlock(block));
        assertEquals(Material.ICE, block.getType(), "left as it is");
    }
}
