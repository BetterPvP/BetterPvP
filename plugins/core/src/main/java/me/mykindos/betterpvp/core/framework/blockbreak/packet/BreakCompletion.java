package me.mykindos.betterpvp.core.framework.blockbreak.packet;

import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.block.SmartBlockInstance;
import me.mykindos.betterpvp.core.utilities.block.BlockBreaks;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/** The one place a dug block actually breaks, and the one place the client's dig is acknowledged after it. */
final class BreakCompletion {

    private final SmartBlockFactory smartBlockFactory;
    private final BreakSessions sessions;
    private final ClientBlockSync client;

    BreakCompletion(SmartBlockFactory smartBlockFactory, BreakSessions sessions, ClientBlockSync client) {
        this.smartBlockFactory = smartBlockFactory;
        this.sessions = sessions;
        this.client = client;
    }

    /**
     * Reset the session's progress after a break attempt. The session is <b>not</b> removed —
     * end-of-session is driven by:
     * <ul>
     *   <li>{@code CANCELLED_DIGGING} packet (player released or retargeted)</li>
     *   <li>{@code BlockBreakProgressServiceImpl#onItemHeldChange} and {@code #onQuit}</li>
     *   <li>A fresh {@code START_DIGGING} replacing this session</li>
     *   <li>The resolver returning {@code !isBreakable()} on the next tick (e.g. block is now AIR)</li>
     * </ul>
     * This means a held left-click survives across:
     * <ul>
     *   <li>A successful break followed by a same-tick block replacement (e.g. Vein Echo respawn)</li>
     *   <li>A {@code BlockBreakEvent} cancelled by a listener (e.g. Clans territory check) —
     *       progress simply restarts from 0 on the next tick</li>
     * </ul>
     * Because we pin {@code BLOCK_BREAK_SPEED} to {@code -Integer.MAX_VALUE} on join, the client
     * never emits {@code FINISHED_DIGGING} on its own and stays in "digging" state until it sees
     * a release/retarget — so it's safe to keep the session alive without producing duplicate
     * client-side break attempts.
     */
    void complete(Player player, Block block, BreakSession session, boolean instant) {
        final boolean targetSmartBlock = smartBlockFactory.isSmartBlock(block);
        session.setProgress(0.0);
        session.setLastStageSent(-1);
        client.clearOverlay(session);

        // Idempotency guard: the tick and the scheduled block-damage dispatch can both
        // try to complete the same instant break on the same tick. Whoever runs first
        // stamps the tick; the second call bails. Tick-stamp instead of an AIR check so
        // a same-tick replacement (e.g. Vein Echo restoring the block) isn't misread as
        // a fresh breakable block.
        if (block.getType().isAir() && !targetSmartBlock) {
            return;
        }

        final boolean broke = breakBlock(player, block, targetSmartBlock, sessions.sequence(session.getPlayerId()));
        if (!instant || !broke) {
            sessions.pause(session.getPlayerId());
        } else {
            sessions.unpause(session.getPlayerId());
        }

        if (broke) {
            // Other players' sessions on this block end, and ours stays: the next tick
            // ends it when the block is air, or carries on if something has replaced the block.
            sessions.cancelAt(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ(),
                    player.getUniqueId());
        }
    }

    /**
     * Performs the authoritative break and then closes the modern-protocol
     * prediction loop the way vanilla does: world state is made authoritative
     * <i>first</i>, then the dig sequence is acked. Because the block is already
     * air (or restored, on a rejected break) when the client processes the ack,
     * the client's predicted state is confirmed in a single round trip with no
     * pre-break revert, so the break shows without a latency-scaled delay or flash.
     *
     * <p>{@link BlockBreaks#breakBlock} wraps {@code ServerPlayerGameMode.destroyBlock}
     * <i>and</i> emits the {@code 2001} break particle and sound that
     * {@code destroyBlock} alone omits, so no break feedback is lost.
     */
    boolean breakBlock(Player player, Block block, boolean smartBlock, int sequence) {
        final boolean broke;
        if (smartBlock) {
            final SmartBlockInstance smartBlockInstance = smartBlockFactory.from(block).orElseThrow();
            broke = smartBlockFactory.breakBlock(player, smartBlockInstance);
        } else {
            broke = BlockBreaks.breakBlock(player, block);
        }

        if (!broke) {
            // Break rejected (protection plugin, cancelled BlockBreakEvent, plugin
            // set air, etc.) — re-assert the real block state before we ack so the
            // client reconciles to truth rather than a phantom air.
            client.resendBlock(player, block);
        }
        client.ackSequence(player, sequence);
        return broke;
    }
}
