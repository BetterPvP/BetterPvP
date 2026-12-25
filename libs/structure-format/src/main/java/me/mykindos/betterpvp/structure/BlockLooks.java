package me.mykindos.betterpvp.structure;

import com.sk89q.worldedit.WorldEditException;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.util.SideEffect;
import com.sk89q.worldedit.util.SideEffectSet;
import com.sk89q.worldedit.util.concurrency.LazyReference;
import com.sk89q.worldedit.world.block.BaseBlock;
import lombok.experimental.UtilityClass;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.enginehub.linbus.stream.LinBinaryIO;
import org.enginehub.linbus.tree.LinCompoundTag;
import org.enginehub.linbus.tree.LinListTag;
import org.enginehub.linbus.tree.LinRootEntry;
import org.enginehub.linbus.tree.LinTag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What a block shows besides its block data: the text on a sign, the skin of a head, the patterns of a banner and the
 * sherds of a pot. It is written as NBT with sorted keys, so two blocks that look the same have the same bytes.
 * <p>
 * Items are left out. A structure is placed many times, and each copy would hand them out again.
 */
@UtilityClass
public class BlockLooks {

    private static final String ID = "id";
    /** Tells players nearby and nothing else. */
    private static final SideEffectSet SENT = SideEffectSet.none().with(SideEffect.NETWORK, SideEffect.State.ON);
    private static final Set<String> SHOWN = Set.of("front_text", "back_text", "is_waxed", "profile",
            "note_block_sound", "patterns", "sherds");

    /** The looks of the block in the world, or null when its block data says it all. */
    public static byte @Nullable [] at(@NotNull World world, int x, int y, int z) {
        return of(BukkitAdapter.adapt(world).getFullBlock(BlockVector3.at(x, y, z)));
    }

    /** Gives the block in the world these looks. It has to be the kind of block they came from. */
    public static void apply(@NotNull World world, @NotNull Schematic.PlacedBlock block) {
        try {
            BukkitAdapter.adapt(world).setBlock(BlockVector3.at(block.getX(), block.getY(), block.getZ()), toBlock(block),
                    SENT);
        } catch (WorldEditException exception) {
            throw new IllegalStateException("Could not place " + block, exception);
        }
    }

    static byte @Nullable [] of(@NotNull BaseBlock block) {
        final LazyReference<LinCompoundTag> tag = block.getNbtReference();
        return tag == null ? null : of(tag.getValue());
    }

    static byte @Nullable [] of(@NotNull LinCompoundTag tag) {
        final LinCompoundTag.Builder shown = LinCompoundTag.builder();
        new TreeMap<>(tag.value()).forEach((key, value) -> {
            if (SHOWN.contains(key)) {
                shown.put(key, sorted(value));
            }
        });
        final LinCompoundTag looks = shown.build();
        if (looks.value().isEmpty()) {
            return null;
        }
        // WorldEdit needs the kind of block entity to write one to a file
        final LinTag<?> id = tag.value().get(ID);
        return new LinRootEntry("", id == null ? looks : looks.toBuilder().put(ID, id).build()).writeToArray();
    }

    static @NotNull BaseBlock toBlock(@NotNull Schematic.PlacedBlock block) {
        final BlockData data = block.getData();
        return block.getLooks() == null ? BukkitAdapter.adapt(data).toBaseBlock()
                : BukkitAdapter.adapt(data).toBaseBlock(LazyReference.computed(read(block.getLooks())));
    }

    static @NotNull LinCompoundTag read(byte @NotNull [] looks) {
        try {
            return LinBinaryIO.readUsing(new DataInputStream(new ByteArrayInputStream(looks)), LinRootEntry::readFrom).value();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static @NotNull LinTag<?> sorted(@NotNull LinTag<?> tag) {
        if (tag instanceof LinCompoundTag compound) {
            final LinCompoundTag.Builder sorted = LinCompoundTag.builder();
            for (Map.Entry<String, ? extends LinTag<?>> entry : new TreeMap<>(compound.value()).entrySet()) {
                sorted.put(entry.getKey(), sorted(entry.getValue()));
            }
            return sorted.build();
        }
        return tag instanceof LinListTag<?> list ? sortedList(list) : tag;
    }

    @SuppressWarnings("unchecked") // Sorting keeps the type of every element
    private static <T extends LinTag<?>> @NotNull LinTag<?> sortedList(@NotNull LinListTag<T> list) {
        final List<T> sorted = new ArrayList<>(list.value().size());
        for (T element : list.value()) {
            sorted.add((T) sorted(element));
        }
        return LinListTag.of(list.elementType(), sorted);
    }
}
