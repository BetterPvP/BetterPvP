package me.mykindos.betterpvp.core.framework.blockbreak.packet;

import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

/**
 * Takes dig packets off the netty thread before vanilla sees them. A dig starts a session, or, when the break is
 * predicted to be instant, shows the block broken at once and leaves the real break to the main thread.
 */
final class DigPacketListener implements PacketListener {

    private final BlockBreakProgressServiceImpl service;
    private final PredictedBreaks predicted;
    private final BreakSessions sessions;
    private final InstantBreakOracle oracle;
    private final ClientBlockSync client;

    DigPacketListener(BlockBreakProgressServiceImpl service, PredictedBreaks predicted, BreakSessions sessions,
                      InstantBreakOracle oracle, ClientBlockSync client) {
        this.service = service;
        this.predicted = predicted;
        this.sessions = sessions;
        this.oracle = oracle;
        this.client = client;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.PLAYER_DIGGING) return;
        if (!(event.getPlayer() instanceof Player player)) return;

        final WrapperPlayClientPlayerDigging packet = new WrapperPlayClientPlayerDigging(event);
        final DiggingAction action = packet.getAction();
        final Vector3i pos = packet.getBlockPosition();
        final UUID worldUid = player.getWorld().getUID();
        final UUID playerId = player.getUniqueId();

        // Track the client's prediction sequence for every dig action so the
        // eventual (possibly many-ticks-later) break can ack it. Sequences are
        // monotonic; acking the latest settles all earlier predictions too.
        sessions.recordSequence(playerId, packet.getSequence());

        switch (action) {
            case START_DIGGING -> {
                final BlockFace face = toBukkitFace(packet.getBlockFace());

                if (tryPredictInstantBreak(player, packet.getSequence(), worldUid, pos, face)) {
                    // Visual already flipped to AIR client-side from this thread;
                    // authoritative break is scheduled. Skip session creation.
                    return;
                }

                event.setCancelled(true);
                client.ackAndResync(player, packet.getSequence(), pos);
                sessions.start(player, worldUid, pos.getX(), pos.getY(), pos.getZ());
                Bukkit.getScheduler().runTask(
                        JavaPlugin.getProvidingPlugin(BlockBreakProgressServiceImpl.class),
                        () -> service.dispatchBlockDamage(player, pos, face));
            }
            case CANCELLED_DIGGING -> {
                event.setCancelled(true);
                client.ackAndResync(player, packet.getSequence(), pos);
                sessions.cancelFor(playerId);
            }
            case FINISHED_DIGGING -> {
                // Client thinks it broke the block; ack + resync forces it to snap back
                // until our framework actually completes the break server-side.
                event.setCancelled(true);
                client.ackAndResync(player, packet.getSequence(), pos);
            }
            default -> { /* SWAP_ITEM, DROP_ITEM, RELEASE_USE_ITEM, etc. — leave alone */ }
        }
    }

    /**
     * Netty-thread fast path for blocks that are guaranteed to break on the very first tick.
     * <p>
     * Detection is done off-thread by reading {@link Block#getType()} (same risk profile as
     * {@link ClientBlockSync#ackAndResync}) and {@link Player#getGameMode()} (cached, safe). If the
     * block qualifies, the dig is acknowledged and the client is shown air at once, with no
     * server-tick wait. The authoritative break then runs on the main thread through
     * {@link PredictedBreaks#commit}, which fires {@link BlockDamageEvent}
     * and breaks the block, or restores the visual if anything rejects the break.
     *
     * @return {@code true} if a prediction was made and the caller should skip its normal flow.
     */
    private boolean tryPredictInstantBreak(Player player, int sequence, UUID worldUid, Vector3i pos, BlockFace face) {
        if (!sessions.mayProgress(player.getUniqueId())) {
            return false; // still in cooldown from a previous non-instant break; can't predict
        }

        final Block block;
        final Material blockType;
        try {
            block = player.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ());
            blockType = block.getType();
        } catch (Throwable t) {
            return false; // off-thread race; fall back to tick-bound flow
        }

        if (blockType.isAir()) return false; // nothing to break; also excludes Nexo-as-AIR

        final ItemStack held = player.getInventory().getItemInMainHand();
        // Three escalating predicates, cheapest first. All are checked again by
        // InstantBreakOracle#resolve on the main thread before the irreversible break, so
        // an optimistic guess costs at most a one-block flicker (then self-heals via
        // the cache) — never an unearned break or a wrong-speed mine:
        //   1. Creative — unconditionally instant.
        //   2. Cache hit — a prior main-thread resolve marked this (block,tool) instant.
        //   3. Off-thread vanilla estimate — makes the *first* break of a pair
        //      (e.g. leaves + shears) instant client-side without waiting for the
        //      cache to warm. Mirrors the resolver's vanilla-fallback path exactly.
        final boolean predict;
        if (InstantBreakOracle.isCreativeInstant(player, held)) {
            predict = true;
        } else {
            final Boolean cached = oracle.cached(blockType, held.getType());
            if (cached != null) {
                predict = cached; // authoritative; never second-guess with the estimate
            } else {
                try {
                    predict = oracle.estimatesInstantVanilla(player, block, blockType, held);
                } catch (Throwable ignored) {
                    return false; // off-thread chunk read raced a write; fall back to tick flow
                }
            }
        }
        if (!predict) return false;

        if (!client.showBroken(player, sequence, pos)) {
            return false;
        }

        // Any in-progress dig is invalidated by this fresh start.
        sessions.cancelFor(player.getUniqueId());

        // Authoritative break next tick. The session map stays empty for this interaction —
        // there's no progress to accumulate.
        Bukkit.getScheduler().runTask(
                JavaPlugin.getProvidingPlugin(BlockBreakProgressServiceImpl.class),
                () -> predicted.commit(player, worldUid, pos, face));
        return true;
    }

    private static BlockFace toBukkitFace(com.github.retrooper.packetevents.protocol.world.BlockFace peFace) {
        if (peFace == null) return BlockFace.UP;
        return switch (peFace) {
            case DOWN -> BlockFace.DOWN;
            case UP -> BlockFace.UP;
            case NORTH -> BlockFace.NORTH;
            case SOUTH -> BlockFace.SOUTH;
            case WEST -> BlockFace.WEST;
            case EAST -> BlockFace.EAST;
            default -> BlockFace.SELF; // OTHER — no Bukkit equivalent
        };
    }
}
