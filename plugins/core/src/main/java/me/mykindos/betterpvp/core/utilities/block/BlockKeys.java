package me.mykindos.betterpvp.core.utilities.block;

import com.jeff_media.morepersistentdatatypes.DataType;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Set;

/** Packs a block's place in its chunk into a key and back, and reads and writes a block's persistent data. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BlockKeys {

    /**
     * Computes a unique key for the given block based on its coordinates inside a chunk.
     * The key represents a combination of the block's X, Y, and Z coordinates.
     *
     * @param block the block for which the unique key is to be computed, must not be null
     * @return an integer representing the unique key for the specified block
     */
    public static long getBlockKey(Block block) {
        final long x = block.getX() % 16;
        final long y = block.getY();
        final long z = block.getZ() % 16;
        return y & 0xFFFF | (x & 0xFF) << 16 | (z & 0xFF) << 24;
    }

    /**
     * Retrieves a block from the world using a key produced by {@link #getBlockKey(Block)}.
     * <p>
     * {@code getBlockKey} packs {@code block.getX() % 16} / {@code block.getZ() % 16} (Java's
     * {@code %} keeps the sign, so blocks in negative chunks store a negative remainder) and the
     * raw (possibly negative) {@code block.getY()}. Decoding therefore must sign-interpret each
     * field and {@link Math#floorMod} the horizontal components back into {@code 0-15}; reading
     * them as unsigned (the previous behaviour) yields out-of-range coordinates for any block in
     * a negative-coordinate chunk or below {@code y=0}. This is backward compatible: the encoding
     * is unchanged, so existing stored keys decode correctly.
     *
     * @param key the unique key representing the block's coordinates
     * @param chunk the chunk in which the block is located, must not be null
     * @return the block corresponding to the given key
     */
    public static Block getBlockByKey(long key, Chunk chunk) {
        final int y = (short) (key & 0xFFFF);
        final int x = Math.floorMod((byte) ((key >> 16) & 0xFF), 16);
        final int z = Math.floorMod((byte) ((key >> 24) & 0xFF), 16);
        return chunk.getBlock(x, y, z);
    }

    /**
     * Get the persistent data container for a block
     *
     * @param block The block to get the container for
     * @return The persistent data container for the block
     */
    public static PersistentDataContainer getPersistentDataContainer(Block block) {
        final Chunk chunk = block.getChunk();
        final PersistentDataContainer chunkPdc = chunk.getPersistentDataContainer();

        // We have no data for this chunk, just make a new one
        if (!chunkPdc.has(CoreNamespaceKeys.BLOCK_TAG_CONTAINER_KEY, DataType.asHashMap(PersistentDataType.LONG, PersistentDataType.TAG_CONTAINER))) {
            return chunkPdc.getAdapterContext().newPersistentDataContainer();
        }

        final HashMap<Long, PersistentDataContainer> blockPdcs = chunkPdc.get(CoreNamespaceKeys.BLOCK_TAG_CONTAINER_KEY, DataType.asHashMap(PersistentDataType.LONG, PersistentDataType.TAG_CONTAINER));
        if (blockPdcs == null) {
            throw new RuntimeException("Block PDCs are null");
        }

        final long blockKey = getBlockKey(block);
        PersistentDataContainer blockPdc = blockPdcs.get(blockKey);
        if(blockPdc != null) {
            return blockPdc;
        }

        // If none was found for this block, just make a new one
        return chunkPdc.getAdapterContext().newPersistentDataContainer();
    }

    /**
     * Set the persistent data container for a block
     *
     * @param block     The block to set the container for
     * @param container The container to set
     */
    public static void setPersistentDataContainer(Block block, PersistentDataContainer container) {
        final Chunk chunk = block.getChunk();
        final PersistentDataContainer chunkPdc = chunk.getPersistentDataContainer();
        // We have no data for this chunk, just make a new one
        if (!chunkPdc.has(CoreNamespaceKeys.BLOCK_TAG_CONTAINER_KEY, DataType.asHashMap(PersistentDataType.LONG, PersistentDataType.TAG_CONTAINER))) {
            HashMap<Long, PersistentDataContainer> blockPdcs = new HashMap<>();
            blockPdcs.put(getBlockKey(block), container);
            chunkPdc.set(CoreNamespaceKeys.BLOCK_TAG_CONTAINER_KEY, DataType.asHashMap(PersistentDataType.LONG, PersistentDataType.TAG_CONTAINER), blockPdcs);
            return;
        }

        HashMap<Long, PersistentDataContainer> blockPdcs = chunkPdc.get(CoreNamespaceKeys.BLOCK_TAG_CONTAINER_KEY, DataType.asHashMap(PersistentDataType.LONG, PersistentDataType.TAG_CONTAINER));
        if (blockPdcs == null) {
            throw new RuntimeException("Block PDCs are null");
        }

        blockPdcs.put(getBlockKey(block), container);
        chunkPdc.set(CoreNamespaceKeys.BLOCK_TAG_CONTAINER_KEY, DataType.asHashMap(PersistentDataType.LONG, PersistentDataType.TAG_CONTAINER), blockPdcs);
    }
}
