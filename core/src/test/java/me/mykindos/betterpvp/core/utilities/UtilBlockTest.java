package me.mykindos.betterpvp.core.utilities;

import me.mykindos.betterpvp.core.utilities.block.BlockKeys;
import me.mykindos.betterpvp.core.utilities.block.BlockShapes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.VoxelShape;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Pins what UtilBlock answers before its methods move to smaller classes (CLANS-121). */
@DisplayName("Block helpers")
class UtilBlockTest {

    private static ServerMock server;
    private static WorldMock world;

    @BeforeAll
    static void start() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("blocks");
    }

    @AfterAll
    static void stop() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("ores, raw ores, logs and unstripped logs")
    void oresAndLogs() {
        assertTrue(UtilBlock.isOre(Material.IRON_ORE));
        assertTrue(UtilBlock.isOre(Material.DEEPSLATE_DIAMOND_ORE));
        assertTrue(UtilBlock.isOre(Material.GILDED_BLACKSTONE));
        assertFalse(UtilBlock.isOre(Material.STONE));
        assertFalse(UtilBlock.isOre(Material.RAW_IRON));

        assertTrue(UtilBlock.isRawOre(Material.STONE));
        assertTrue(UtilBlock.isRawOre(Material.DEEPSLATE_GOLD_ORE));
        assertFalse(UtilBlock.isRawOre(Material.DIAMOND_ORE));

        assertTrue(UtilBlock.isLog(Material.OAK_LOG));
        assertTrue(UtilBlock.isLog(Material.STRIPPED_SPRUCE_LOG));
        assertFalse(UtilBlock.isLog(Material.OAK_PLANKS));
        assertTrue(UtilBlock.isNonStrippedLog(Material.CHERRY_LOG));
        assertFalse(UtilBlock.isNonStrippedLog(Material.STRIPPED_OAK_LOG));
        assertFalse(UtilBlock.isNonStrippedLog(Material.PALE_OAK_LOG));
    }

    @Test
    @DisplayName("seeds and cultivation")
    void farming() {
        assertTrue(UtilBlock.isSeed(Material.WHEAT_SEEDS));
        assertTrue(UtilBlock.isSeed(Material.BEETROOT_SEEDS));
        assertFalse(UtilBlock.isSeed(Material.BEETROOTS));
        assertTrue(UtilBlock.isCultivation(Material.BEETROOTS));
        assertFalse(UtilBlock.isCultivation(Material.BEETROOT_SEEDS));
        assertTrue(UtilBlock.isCultivation(Material.SWEET_BERRY_BUSH));
        assertFalse(UtilBlock.isCultivation(Material.OAK_SAPLING));
    }

    @Test
    @DisplayName("solid, air foliage, sticky, stone-based and usable")
    void kinds() {
        assertTrue(UtilBlock.solid(Material.STONE));
        assertTrue(UtilBlock.solid(Material.SNOW), "a snow layer counts as solid");
        assertFalse(UtilBlock.solid(Material.SHORT_GRASS));
        assertTrue(UtilBlock.airFoliage(Material.SHORT_GRASS));
        assertFalse(UtilBlock.airFoliage(Material.DIRT));

        assertTrue(UtilBlock.isStickyBlock(Material.SLIME_BLOCK));
        assertTrue(UtilBlock.isStickyBlock(Material.HONEY_BLOCK));
        assertFalse(UtilBlock.isStickyBlock(Material.STONE));

        assertTrue(UtilBlock.isStoneBased(Material.STONE));
        assertTrue(UtilBlock.isStoneBased(Material.DEEPSLATE));
        assertFalse(UtilBlock.isStoneBased(Material.DIRT));

        assertTrue(UtilBlock.usable(Material.OAK_STAIRS));
        assertTrue(UtilBlock.usable(Material.OAK_FENCE));
        assertTrue(UtilBlock.usable(Material.OAK_LOG));
        assertFalse(UtilBlock.usable(Material.DIRT));
    }

    @Test
    @DisplayName("the six faces, or all twenty-six neighbours with diagonals")
    void surrounding() {
        final Block center = world.getBlockAt(0, 70, 0);

        assertEquals(6, new HashSet<>(BlockShapes.getSurrounding(center, false)).size());
        assertEquals(26, new HashSet<>(BlockShapes.getSurrounding(center, true)).size());
        assertFalse(BlockShapes.getSurrounding(center, true).contains(center));
    }

    @Test
    @DisplayName("a block key finds its block again, in negative chunks too")
    void blockKeys() {
        for (Block block : List.of(world.getBlockAt(5, 70, 9), world.getBlockAt(-3, 20, -17),
                world.getBlockAt(31, 0, -1))) {
            final long key = BlockKeys.getBlockKey(block);
            assertEquals(block, BlockKeys.getBlockByKey(key, block.getChunk()), "for " + block);
        }
    }

    @Test
    @DisplayName("a player standing on stone is grounded and standing on stone, and one in the air is not")
    void footing() {
        final Player onStone = playerAt(64, Material.STONE);
        assertTrue(UtilBlock.isGrounded(onStone));
        assertTrue(UtilBlock.isStandingOn(onStone, Material.STONE));
        assertFalse(UtilBlock.isStandingOn(onStone, Material.DIRT));

        final Player falling = playerAt(80, Material.STONE);
        assertFalse(UtilBlock.isGrounded(falling));
        assertFalse(UtilBlock.isStandingOn(falling, Material.STONE));
    }

    @Test
    @DisplayName("standing in water or lava is being in liquid")
    void liquid() {
        assertTrue(UtilBlock.isInWater(playerIn(Material.WATER)));
        assertTrue(UtilBlock.isInLiquid(playerIn(Material.WATER)));
        assertTrue(UtilBlock.isInLava(playerIn(Material.LAVA)));
        assertTrue(UtilBlock.isInLiquid(playerIn(Material.LAVA)));
        assertFalse(UtilBlock.isInLiquid(playerIn(Material.AIR)));
    }

    /**
     * A player whose feet are at {@code feetY} in a world of {@code ground} up to y=64, so standing at 64 is
     * standing on it. MockBukkit does not give blocks a collision shape, so the world is mocked.
     */
    private static Player playerAt(double feetY, Material ground) {
        final World mocked = mock(World.class);
        when(mocked.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> {
            final int y = call.getArgument(1);
            return cube(mocked, call.getArgument(0), y, call.getArgument(2), y < 64 ? ground : Material.AIR);
        });
        when(mocked.getBlockAt(any(Location.class))).thenAnswer(call -> {
            final Location at = call.getArgument(0);
            return mocked.getBlockAt(at.getBlockX(), at.getBlockY(), at.getBlockZ());
        });
        final Player player = mock(Player.class);
        when(player.getWorld()).thenReturn(mocked);
        when(player.getBoundingBox()).thenReturn(new BoundingBox(0.2, feetY, 0.2, 0.8, feetY + 1.8, 0.8));
        return player;
    }

    private static Block cube(World world, int x, int y, int z, Material type) {
        final Block block = mock(Block.class);
        when(block.getType()).thenReturn(type);
        when(block.getLocation()).thenReturn(new Location(world, x, y, z));
        final VoxelShape shape = mock(VoxelShape.class);
        when(shape.getBoundingBoxes()).thenReturn(type.isAir()
                ? List.of() : List.of(new BoundingBox(0, 0, 0, 1, 1, 1)));
        when(block.getCollisionShape()).thenReturn(shape);
        return block;
    }

    /** A player whose feet are in a block of {@code type}, neither swimming nor in a bubble column. */
    private static Player playerIn(Material type) {
        final Block feet = mock(Block.class);
        when(feet.getType()).thenReturn(type);
        when(feet.getBlockData()).thenReturn(type.createBlockData());
        final Location location = mock(Location.class);
        when(location.getBlock()).thenReturn(feet);
        final Player player = mock(Player.class);
        when(player.getLocation()).thenReturn(location);
        return player;
    }
}
