package me.mykindos.betterpvp.buildmod;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

/** What the world looks like from above, in the colors of the game's own maps. Chunks that are gone keep how they looked last. */
final class MapGround {

    private static final int SIDE = 16;
    private static final int DEEP = 8;

    private final Map<Long, int[]> chunks = new HashMap<>();
    private @Nullable ClientLevel level;

    void register() {
        ClientChunkEvents.CHUNK_UNLOAD.register((from, chunk) -> {
            enter(from);
            look(from, chunk);
        });
    }

    private void enter(ClientLevel next) {
        if (level != next) {
            chunks.clear();
            level = next;
        }
    }

    /** Looks again at every chunk that is there, as far as the player can see. */
    void refresh(ClientLevel next, BlockPos player, int distance) {
        enter(next);
        for (int x = -distance; x <= distance; x++) {
            for (int z = -distance; z <= distance; z++) {
                if (next.getChunkSource().getChunk((player.getX() >> 4) + x, (player.getZ() >> 4) + z, ChunkStatus.FULL, false) instanceof LevelChunk chunk) {
                    look(next, chunk);
                }
            }
        }
    }

    private void look(ClientLevel from, LevelChunk chunk) {
        final int[] colors = new int[SIDE * SIDE];
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 0; x < SIDE; x++) {
            int north = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, 0);
            for (int z = 0; z < SIDE; z++) {
                final int height = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                colors[z * SIDE + x] = colorOf(from, chunk, at.set(chunk.getPos().getBlockX(x), height, chunk.getPos().getBlockZ(z)), north);
                north = height;
            }
        }
        chunks.put(key(chunk.getPos().x(), chunk.getPos().z()), colors);
    }

    /** Transparent over the void. */
    private static int colorOf(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos at, int north) {
        final int height = at.getY();
        BlockState block = chunk.getBlockState(at);
        // Glass has no color of its own
        while (block.getMapColor(level, at) == MapColor.NONE && at.getY() > level.getMinY()) {
            block = chunk.getBlockState(at.move(0, -1, 0));
        }
        final MapColor color = block.getMapColor(level, at);
        if (color == MapColor.NONE) {
            return 0;
        }
        if (color == MapColor.WATER) {
            int depth = 0;
            while (depth < DEEP && !chunk.getFluidState(at).isEmpty()) {
                at.move(0, -1, 0);
                depth++;
            }
            return color.calculateARGBColor(depth < 3 ? MapColor.Brightness.HIGH : depth < DEEP ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW);
        }
        return color.calculateARGBColor(height > north ? MapColor.Brightness.HIGH : height < north ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL);
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /** The colors of a chunk, a row for each z. Null for one that nobody has been near. */
    int @Nullable [] chunk(int x, int z) {
        return chunks.get(key(x, z));
    }
}
