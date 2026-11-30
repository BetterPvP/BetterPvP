package me.mykindos.betterpvp.core.framework.blockbreak.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerAcknowledgeBlockChanges;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockBreakAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

/**
 * Everything the block-break framework tells the client directly: prediction acknowledgements, block re-sends and
 * the destruction-stage overlay. Dig packets are cancelled before vanilla sees them, so vanilla's own acks and
 * resyncs never run, and these stand in for them.
 */
final class ClientBlockSync {

    private static final int VIEW_RADIUS_SQ = 64 * 64;

    /**
     * Vanilla's {@code ServerGamePacketListenerImpl#ackBlockChangesUpTo}: records
     * the highest settled prediction sequence; the connection flushes a single
     * {@code ClientboundBlockChangedAckPacket} for it at end of tick. Negative
     * sequences are illegal in vanilla (they disconnect the player), so we skip
     * acking when we never observed a real sequence.
     */
    void ackSequence(Player player, int sequence) {
        if (sequence < 0) return;
        ((CraftPlayer) player).getHandle().connection.ackBlockChangesUpTo(sequence);
    }

    /** Re-sends the real block to a player whose break was rejected, so their client shows the truth. */
    void resendBlock(Player player, Block block) {
        final ServerPlayer handle = ((CraftPlayer) player).getHandle();
        handle.connection.send(new ClientboundBlockUpdatePacket(
                handle.level(), new BlockPos(block.getX(), block.getY(), block.getZ())));
    }

    /** Re-asserts the authoritative block state to one player and settles their prediction sequence. */
    void restoreAndAck(Player player, Block block, int sequence) {
        resendBlock(player, block);
        ackSequence(player, sequence);
    }

    /**
     * Closes the modern-protocol prediction loop for a cancelled dig packet,
     * <b>fully on the netty thread</b> for zero perceptual delay:
     * <ol>
     *   <li>{@link WrapperPlayServerAcknowledgeBlockChanges} — settles the
     *       client's prediction sequence so it stops floating unconfirmed.</li>
     *   <li>{@link WrapperPlayServerBlockChange} — re-asserts the current block
     *       state, interrupting any in-flight client mining animation/sound.</li>
     * </ol>
     * Reading {@code BlockData} off-thread isn't officially guaranteed safe in
     * Bukkit, but in Paper it pulls from final-ish chunk-array slots and the
     * only failure mode is racing a concurrent write to that exact position —
     * extremely unlikely here since we just received a dig packet targeting it.
     * If a read does fail, the catch swallows it and the next animation tick
     * still self-corrects via the overlay packet.
     */
    void ackAndResync(Player player, int sequence, Vector3i pos) {
        final var user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        user.sendPacket(new WrapperPlayServerAcknowledgeBlockChanges(sequence));

        try {
            final Block block = player.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ());
            user.sendPacket(new WrapperPlayServerBlockChange(pos,
                    SpigotConversionUtil.fromBukkitBlockData(block.getBlockData())));
        } catch (Throwable ignored) {
            // Off-thread chunk read raced a write; skip resync this round.
        }
    }

    /**
     * Acknowledges the dig and shows the block as air to the digger at once, from the packet thread, for a break
     * predicted to be instant.
     *
     * @return false if the air block could not be sent, so the caller falls back to the tick path
     */
    boolean showBroken(Player player, int sequence, Vector3i pos) {
        final var user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        user.sendPacket(new WrapperPlayServerAcknowledgeBlockChanges(sequence));
        try {
            user.sendPacket(new WrapperPlayServerBlockChange(pos,
                    SpigotConversionUtil.fromBukkitBlockData(Bukkit.createBlockData(Material.AIR))));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Pins the player's block-break speed so far below zero that their client never finishes a dig on its own, and
     * every break comes from the server's progress instead.
     */
    void stopClientSideBreaking(Player player) {
        final AttributeInstance attribute = player.getAttribute(Attribute.BLOCK_BREAK_SPEED);
        if (attribute != null) {
            attribute.setBaseValue(0);
            final NamespacedKey key = NamespacedKey.fromString("betterpvp:mining");
            attribute.addTransientModifier(new AttributeModifier(
                    key,
                    -Integer.MAX_VALUE,
                    AttributeModifier.Operation.ADD_NUMBER
            ));
        }
    }

    /** Clears a session's destruction-stage overlay for everyone near it. */
    void clearOverlay(BreakSession session) {
        final World world = Bukkit.getWorld(session.getWorldUid());
        if (world == null) return;
        showStage(world, session.getBlockPos(), session.getAnimationEntityId(), (byte) -1);
    }

    /** Sends a destruction stage, or -1 for none, to every player within view of the block. */
    void showStage(World world, Vector3i pos, int entityId, byte stage) {
        final WrapperPlayServerBlockBreakAnimation packet =
                new WrapperPlayServerBlockBreakAnimation(entityId, pos, stage);

        final double cx = pos.getX() + 0.5, cy = pos.getY() + 0.5, cz = pos.getZ() + 0.5;
        for (Player viewer : world.getPlayers()) {
            final Location l = viewer.getLocation();
            final double dx = l.getX() - cx, dy = l.getY() - cy, dz = l.getZ() - cz;
            if (dx * dx + dy * dy + dz * dz <= VIEW_RADIUS_SQ) {
                PacketEvents.getAPI().getPlayerManager().getUser(viewer).sendPacket(packet);
            }
        }
    }
}
