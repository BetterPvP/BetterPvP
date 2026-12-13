package me.mykindos.betterpvp.core.world.terrain;

import org.bukkit.Chunk;
import org.bukkit.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DisplayName("A terrain mask records each column's terrain, interior by default, and survives a save")
class TerrainMaskTest {

    @TempDir
    Path folder;

    private final World world = mock(World.class);

    @Test
    @DisplayName("an unmarked column is interior, and marking it interior again clears it")
    void unmarkedColumnsAreInterior() {
        final TerrainMask mask = new TerrainMask(world);
        assertTrue(mask.isEmpty());
        assertEquals(TerrainType.INTERIOR, mask.get(100, -100));

        mask.set(-17, 5, TerrainType.OCEAN);
        mask.set(-18, 5, TerrainType.BEACH);
        assertEquals(TerrainType.OCEAN, mask.get(-17, 5));
        assertEquals(TerrainType.BEACH, mask.get(-18, 5));
        assertEquals(TerrainType.INTERIOR, mask.get(-17, 6));

        mask.set(-17, 5, TerrainType.INTERIOR);
        mask.set(500, 500, TerrainType.INTERIOR);
        assertEquals(TerrainType.INTERIOR, mask.get(-17, 5));
        assertEquals(TerrainType.INTERIOR, mask.get(500, 500));
        assertSame(world, mask.getWorld());
    }

    @Test
    @DisplayName("covered chunks are the chunks holding at least one column of that terrain")
    void coveredChunksHoldTheTerrain() {
        final TerrainMask mask = new TerrainMask(world);
        mask.set(0, 0, TerrainType.OCEAN);
        mask.set(15, 15, TerrainType.OCEAN);
        mask.set(16, 0, TerrainType.MOUNTAIN);
        mask.set(-1, 0, TerrainType.OCEAN);

        assertEquals(Set.of(Chunk.getChunkKey(0, 0), Chunk.getChunkKey(-1, 0)),
                Set.copyOf(mask.coveredChunks(TerrainType.OCEAN)));
        assertEquals(Set.of(Chunk.getChunkKey(1, 0)), Set.copyOf(mask.coveredChunks(TerrainType.MOUNTAIN)));
        assertTrue(mask.coveredChunks(TerrainType.BEACH).isEmpty());
    }

    @Test
    @DisplayName("a saved mask loads with every column as it was")
    void aSavedMaskLoads() throws IOException {
        final TerrainMask mask = new TerrainMask(world);
        mask.set(3, 4, TerrainType.MOUNTAIN);
        mask.set(-40, 70, TerrainType.BEACH);
        final File file = folder.resolve("terrain.mask").toFile();

        mask.save(file);
        final TerrainMask loaded = TerrainMask.load(file, world);

        assertEquals(TerrainType.MOUNTAIN, loaded.get(3, 4));
        assertEquals(TerrainType.BEACH, loaded.get(-40, 70));
        assertEquals(TerrainType.INTERIOR, loaded.get(3, 5));
        assertFalse(loaded.isEmpty());
    }

    @Test
    @DisplayName("a file that isn't a mask, or a newer version, is refused, and an unknown id reads as interior")
    void badFilesAreRefused() throws IOException {
        final File wrong = folder.resolve("wrong").toFile();
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(wrong))) {
            out.writeInt(42);
        }
        assertThrows(IOException.class, () -> TerrainMask.load(wrong, world));

        final File newer = folder.resolve("newer").toFile();
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(newer))) {
            out.writeInt(0x544D_5348);
            out.writeInt(2);
        }
        assertThrows(IOException.class, () -> TerrainMask.load(newer, world));

        assertEquals(TerrainType.INTERIOR, TerrainType.byId((byte) 9));
        assertEquals(TerrainType.INTERIOR, TerrainType.byId((byte) -1));
        assertEquals(TerrainType.BEACH, TerrainType.byId((byte) 2));
    }
}
