package me.mykindos.betterpvp.core.utilities.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Breaking a block as a player would, and the break particles and sound on their own.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BlockBreaks {

    /**
     * Breaks the given block as if the player mined it. Fires {@link BlockBreakEvent}
     * via {@link Player#breakBlock(Block)}, which respects vanilla protections, drops items naturally,
     * and applies tool durability. On success, plays the vanilla block-break particle and sound effect
     * via the same NMS {@code levelEvent} call.
     *
     * @param player the player breaking the block
     * @param block  the block to break
     * @return {@code true} if the block was broken; {@code false} if cancelled or already air
     */
    public static boolean breakBlock(@NotNull Player player, @NotNull Block block) {
        if (block.getType().isAir()) return false;
        // Capture state BEFORE the block is broken — it becomes air after Player#breakBlock.
        final BlockData data = block.getBlockData();
        final boolean broken = player.breakBlock(block);
        if (broken) {
            playBlockEffect(block, data);
        }
        return broken;
    }

    public static void playBlockEffect(@NotNull Block block, @NotNull BlockData data) {
        BlockEffects.broadcast(block, data);
    }

    /**
     * The same break particles and sound as {@link #playBlockEffect(Block, BlockData)}, sent to one player instead of
     * broadcast to everyone nearby.
     * <p>
     * Needed wherever a block's state is per viewer: broadcasting a break announces it to players for whom that block
     * never changed, and they would see a block shatter and stay standing. The level-event ids are identical, so a
     * targeted break is indistinguishable from a broadcast one to the player who caused it.
     *
     * @param player the only player who should see and hear it
     * @param block  the block being broken
     * @param data   the block data to shatter — captured before the change, since the block may already have moved on
     */
    public static void playBlockEffect(@NotNull Player player, @NotNull Block block, @NotNull BlockData data) {
        BlockEffects.send(player, block, data);
    }
}
