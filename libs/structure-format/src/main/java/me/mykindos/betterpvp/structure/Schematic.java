package me.mykindos.betterpvp.structure;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Value;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * An immutable, format-agnostic snapshot of a block volume in origin-relative coordinates.
 * <p>
 * A {@link Schematic} carries no Bukkit world or FAWE types beyond {@link BlockData}; it is produced by a
 * {@link SchematicFormat} (one per file type). Core places and pastes it. Coordinates are relative to the
 * volume's minimum corner — pasting at a {@code Location} places that corner at the location.
 */
@Getter
public final class Schematic {

    private final int width;
    private final int height;
    private final int length;
    /** The author-chosen anchor (the FAWE {@code //copy} origin), in min-relative coordinates. */
    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final List<PlacedBlock> blocks;
    /**
     * Mapper data-points captured with the blocks, in the same anchor-relative space. Empty for a plain block
     * schematic, which is why a {@code .schem} still loads through this model unchanged.
     */
    private final List<CapturedRegion> regions;
    /** The facing the author had when capturing; a paste rotates by the difference from this. */
    private final float anchorYaw;

    public Schematic(int width, int height, int length, @NotNull List<PlacedBlock> blocks) {
        this(width, height, length, 0, 0, 0, blocks);
    }

    public Schematic(int width, int height, int length, int anchorX, int anchorY, int anchorZ,
                     @NotNull List<PlacedBlock> blocks) {
        this(width, height, length, anchorX, anchorY, anchorZ, blocks, List.of(), 0f);
    }

    public Schematic(int width, int height, int length, int anchorX, int anchorY, int anchorZ,
                     @NotNull List<PlacedBlock> blocks, @NotNull List<CapturedRegion> regions, float anchorYaw) {
        this.width = width;
        this.height = height;
        this.length = length;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.blocks = List.copyOf(blocks);
        this.regions = List.copyOf(regions);
        this.anchorYaw = anchorYaw;
    }

    /** Returns a copy of this schematic carrying {@code regions} and the facing they were captured with. */
    public @NotNull Schematic withRegions(@NotNull List<CapturedRegion> regions, float anchorYaw) {
        return new Schematic(width, height, length, anchorX, anchorY, anchorZ, blocks, regions, anchorYaw);
    }

    /**
     * @return the number of blocks captured (air included, so animation frames can clear cells)
     */
    public int blockCount() {
        return blocks.size();
    }

    /**
     * A single block at an origin-relative position.
     */
    @Value
    @AllArgsConstructor
    public static class PlacedBlock {
        int x;
        int y;
        int z;
        @NotNull BlockData data;
        /** What the block data can't say, such as the text on a sign, as {@link BlockLooks} writes it. */
        byte @Nullable [] looks;

        public PlacedBlock(int x, int y, int z, @NotNull BlockData data) {
            this(x, y, z, data, null);
        }
    }
}
