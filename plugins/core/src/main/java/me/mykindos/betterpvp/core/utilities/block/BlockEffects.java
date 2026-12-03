package me.mykindos.betterpvp.core.utilities.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The server-internal half of {@link BlockBreaks#playBlockEffect}. Kept apart so that {@link BlockBreaks} loads without
 * the server's own classes, as it must in plugin tests.
 */
final class BlockEffects {

    private BlockEffects() {
    }

    static void broadcast(@NotNull Block block, @NotNull BlockData data) {
        // Capture the state before the block breaks, since it is air after Player#breakBlock
        final BlockState capturedState = ((CraftBlockData) data).getState();
        final LevelAccessor nmsWorld = ((CraftBlock) block).getLevel();
        final BlockPos position = ((CraftBlock) block).getPosition();
        if (capturedState.getBlock() instanceof BaseFireBlock) {
            nmsWorld.levelEvent(1009, position, 0);
        } else {
            nmsWorld.levelEvent(2001, position, net.minecraft.world.level.block.Block.getId(capturedState));
        }
    }

    static void send(@NotNull Player player, @NotNull Block block, @NotNull BlockData data) {
        final BlockState capturedState = ((CraftBlockData) data).getState();
        final BlockPos position = ((CraftBlock) block).getPosition();
        final int event = capturedState.getBlock() instanceof BaseFireBlock ? 1009 : 2001;
        final int argument = capturedState.getBlock() instanceof BaseFireBlock
                ? 0
                : net.minecraft.world.level.block.Block.getId(capturedState);
        ((CraftPlayer) player).getHandle().connection
                .send(new ClientboundLevelEventPacket(event, position, argument, false));
    }

}
