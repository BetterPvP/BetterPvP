package me.mykindos.betterpvp.core.world.schematic;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Value;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.store.RecordCodec;
import me.mykindos.betterpvp.core.framework.store.RecordStore;
import me.mykindos.betterpvp.structure.Schematic;
import org.bukkit.Bukkit;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Crash-surviving record of a <em>batch of blocks</em> stored under an id: the precise set of (position, block data)
 * pairs needed to put a region of the world back exactly as it was. Whatever pastes into the world keeps the undo for
 * what it pasted here, so a restart can back it out cleanly instead of blindly airing the whole footprint, which would
 * erase tall grass, flowers and other decoration sitting in the cells it overlapped.
 * <p>
 * One file per batch under {@code cache/block-batches/}, keyed by {@code world:id} (a template world cloned into
 * several runtime worlds carries the same Mapper region ids, so the world qualifies the id); a thin facade over the
 * generic {@link RecordStore} that owns the {@link Batch} shape, the store owns the I/O.
 * <p>
 * The composite key is derived from the {@link Batch}'s own fields ({@link BatchCodec#key}), not from the on-disk file
 * name, so a record written before the world was folded into the key still loads correctly under the new composite key
 * — its world was already persisted, only unused by lookups.
 */
@Singleton
@CustomLog
public class BlockBatchStore {

    private final RecordStore<Batch> store;

    @Inject
    public BlockBatchStore(@NotNull Core core) {
        this.store = new RecordStore<>(new File(core.getDataFolder(), "cache/block-batches"),
                new BatchCodec());
    }

    /** Records (overwriting any prior record) the blocks held under {@code (world, id)}. */
    public void save(@NotNull UUID id, @NotNull String world, @NotNull List<Schematic.PlacedBlock> blocks) {
        store.put(new Batch(id, world, blocks));
    }

    /** The batch held under {@code (world, id)}, or empty if none was recorded. */
    public @NotNull Optional<Batch> get(@NotNull UUID id, @NotNull String world) {
        return store.get(compositeKey(id, world));
    }

    /** Drops a batch entirely — used when its owner is permanently removed. */
    public void clear(@NotNull UUID id, @NotNull String world) {
        store.remove(compositeKey(id, world));
    }

    /** Drops every batch belonging to {@code world} — used when a world (e.g. a destroyed island instance) is torn down, so its cache never outlives the world folder. */
    public int purgeWorld(@NotNull String world) {
        return store.removeIf(batch -> batch.getWorld().equals(world));
    }

    private static @NotNull String compositeKey(@NotNull UUID id, @NotNull String world) {
        return world + ":" + id;
    }

    /** A batch of blocks keyed by id: its world and the positioned block data to write back. */
    @Value
    public static class Batch {
        UUID id;
        String world;
        List<Schematic.PlacedBlock> blocks;
    }

    /** Serialises a {@link Batch}; blocks whose data no longer parses (a material removed across versions) are dropped. */
    private static final class BatchCodec implements RecordCodec<Batch> {
        @Override
        public @NotNull String key(@NotNull Batch batch) {
            return compositeKey(batch.id, batch.world);
        }

        @Override
        public void write(@NotNull DataOutputStream out, @NotNull Batch batch) throws IOException {
            out.writeUTF(batch.id.toString());
            out.writeUTF(batch.world);
            out.writeInt(batch.blocks.size());
            for (Schematic.PlacedBlock block : batch.blocks) {
                out.writeInt(block.getX());
                out.writeInt(block.getY());
                out.writeInt(block.getZ());
                out.writeUTF(block.getData().getAsString());
            }
            // After the blocks, since records without looks end there
            for (Schematic.PlacedBlock block : batch.blocks) {
                final byte[] looks = block.getLooks() == null ? new byte[0] : block.getLooks();
                out.writeInt(looks.length);
                out.write(looks);
            }
        }

        @Override
        public @NotNull Batch read(@NotNull DataInputStream in) throws IOException {
            final UUID id = UUID.fromString(in.readUTF());
            final String world = in.readUTF();
            final int count = in.readInt();
            final List<Schematic.PlacedBlock> blocks = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                final int x = in.readInt();
                final int y = in.readInt();
                final int z = in.readInt();
                final String data = in.readUTF();
                try {
                    final BlockData blockData = Bukkit.createBlockData(data);
                    blocks.add(new Schematic.PlacedBlock(x, y, z, blockData));
                } catch (IllegalArgumentException invalid) {
                    log.warn("Dropping unparseable block '{}' from block batch {}", data, id).submit();
                    blocks.add(null);
                }
            }
            if (in.available() > 0) {
                for (int i = 0; i < count; i++) {
                    final byte[] looks = in.readNBytes(in.readInt());
                    final Schematic.PlacedBlock block = blocks.get(i);
                    if (block != null && looks.length > 0) {
                        blocks.set(i, new Schematic.PlacedBlock(block.getX(), block.getY(), block.getZ(), block.getData(), looks));
                    }
                }
            }
            blocks.removeIf(Objects::isNull);
            return new Batch(id, world, blocks);
        }
    }
}
