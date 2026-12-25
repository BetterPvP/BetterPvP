package me.mykindos.betterpvp.core.world.schematic;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.structure.Schematic;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The block batch store keeps batches of blocks per world on disk")
class BlockBatchStoreTest {

    @TempDir
    Path folder;

    private final Core core = mock(Core.class);
    private final UUID tree = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        when(core.getDataFolder()).thenReturn(folder.toFile());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a saved batch reads back, also from a fresh store after a restart")
    void survivesARestart() {
        final BlockBatchStore store = new BlockBatchStore(core);
        store.save(tree, "island", List.of(block(1, 64, 2, Material.OAK_LOG), block(1, 65, 2, Material.OAK_LEAVES)));

        assertBatch(store.get(tree, "island").orElseThrow());
        assertBatch(new BlockBatchStore(core).get(tree, "island").orElseThrow());
    }

    @Test
    @DisplayName("the text of a sign is kept with it")
    void keepsLooks() {
        final BlockBatchStore store = new BlockBatchStore(core);
        store.save(tree, "island", List.of(block(0, 64, 0, Material.STONE), new Schematic.PlacedBlock(1, 64, 0,
                Bukkit.createBlockData(Material.OAK_SIGN), new byte[]{1, 2, 3}), block(2, 64, 0, Material.STONE)));

        final List<Schematic.PlacedBlock> blocks = new BlockBatchStore(core).get(tree, "island").orElseThrow().getBlocks();
        assertNull(blocks.get(0).getLooks());
        assertArrayEquals(new byte[]{1, 2, 3}, blocks.get(1).getLooks());
        assertNull(blocks.get(2).getLooks());
    }

    @Test
    @DisplayName("a record from before looks were kept still reads")
    void readsOlderRecords() throws IOException {
        final BlockBatchStore store = new BlockBatchStore(core);
        store.save(tree, "island", List.of(block(1, 64, 2, Material.OAK_LOG), block(1, 65, 2, Material.OAK_LEAVES)));
        final Path file = onlyRecord();
        final byte[] bytes = Files.readAllBytes(file);
        // Without the two lengths at the end
        Files.write(file, Arrays.copyOf(bytes, bytes.length - 2 * Integer.BYTES));

        assertBatch(new BlockBatchStore(core).get(tree, "island").orElseThrow());
    }

    private Path onlyRecord() throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(Files::isRegularFile).findFirst().orElseThrow();
        }
    }

    @Test
    @DisplayName("the same id in another world is a different batch, and saving again replaces it")
    void keyedByWorldAndId() {
        final BlockBatchStore store = new BlockBatchStore(core);
        store.save(tree, "island", List.of(block(0, 64, 0, Material.STONE)));
        store.save(tree, "island", List.of(block(5, 64, 5, Material.DIRT)));

        assertTrue(store.get(tree, "elsewhere").isEmpty());
        final List<Schematic.PlacedBlock> blocks = store.get(tree, "island").orElseThrow().getBlocks();
        assertEquals(1, blocks.size());
        assertEquals(Material.DIRT, blocks.getFirst().getData().getMaterial());
    }

    @Test
    @DisplayName("clearing drops one batch, and purging a world drops all of that world's batches")
    void clearAndPurge() {
        final BlockBatchStore store = new BlockBatchStore(core);
        final UUID other = UUID.randomUUID();
        store.save(tree, "island", List.of(block(0, 64, 0, Material.STONE)));
        store.save(other, "island", List.of(block(0, 64, 0, Material.STONE)));
        store.save(tree, "mainland", List.of(block(0, 64, 0, Material.STONE)));

        store.clear(tree, "mainland");
        assertTrue(store.get(tree, "mainland").isEmpty());

        assertEquals(2, store.purgeWorld("island"));
        assertTrue(store.get(tree, "island").isEmpty());
        assertTrue(new BlockBatchStore(core).get(other, "island").isEmpty());
    }

    @Test
    @DisplayName("a block whose data no longer parses is dropped when the batch is read back")
    void unparseableBlocksAreDropped() {
        final BlockData removed = mock(BlockData.class);
        when(removed.getAsString()).thenReturn("minecraft:block_from_an_old_version");
        new BlockBatchStore(core).save(tree, "island",
                List.of(block(1, 64, 2, Material.OAK_LOG), new Schematic.PlacedBlock(9, 9, 9, removed)));

        final List<Schematic.PlacedBlock> blocks = new BlockBatchStore(core).get(tree, "island").orElseThrow().getBlocks();

        assertEquals(1, blocks.size());
        assertEquals(Material.OAK_LOG, blocks.getFirst().getData().getMaterial());
    }

    private void assertBatch(BlockBatchStore.Batch batch) {
        assertEquals(tree, batch.getId());
        assertEquals("island", batch.getWorld());
        assertEquals(2, batch.getBlocks().size());
        final Schematic.PlacedBlock leaves = batch.getBlocks().get(1);
        assertEquals(1, leaves.getX());
        assertEquals(65, leaves.getY());
        assertEquals(2, leaves.getZ());
        assertEquals(Material.OAK_LEAVES, leaves.getData().getMaterial());
    }

    private static Schematic.PlacedBlock block(int x, int y, int z, Material material) {
        return new Schematic.PlacedBlock(x, y, z, Bukkit.createBlockData(material));
    }
}
