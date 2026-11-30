package me.mykindos.betterpvp.core.framework.blockbreak.packet;

import com.github.retrooper.packetevents.util.Vector3i;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Who is digging what, and when each player may dig again. Written from the packet thread and read on the main
 * thread, so every map is concurrent.
 */
final class BreakSessions {

    /** Synthetic entity ids for animation packets — negative to avoid colliding with real entities. */
    private static final AtomicInteger ENTITY_ID_SOURCE = new AtomicInteger(-2_000_000_000);

    /**
     * Vanilla inter-break delay: 6 ticks (300 ms) between consecutive non-instant breaks.
     * Instant breaks (damage ≥ 1 in a single tick) bypass this entirely — see Minecraft Wiki "Breaking".
     */
    private static final long INTER_BREAK_COOLDOWN_MS = 300L;

    private final ClientBlockSync client;

    /** At most one session per player. Starting a dig ends the one before it. */
    private final ConcurrentHashMap<UUID, BreakSession> sessions = new ConcurrentHashMap<>();
    /** Wall-clock millis at which the player's next non-instant break may begin accumulating progress. */
    private final ConcurrentHashMap<UUID, Long> nextAllowedProgressMillis = new ConcurrentHashMap<>();
    /**
     * Latest dig-action prediction sequence per player. Because we cancel the vanilla
     * {@code PLAYER_DIGGING} packet, the vanilla {@code ackBlockChangesUpTo} (fired by
     * {@code ServerGamePacketListenerImpl} right after {@code handleBlockBreakAction})
     * never runs. We replay it ourselves <i>after</i> the break so the client's
     * prediction settles against the post-break (air) state in one round trip,
     * exactly like vanilla — instead of reverting to the pre-break state first.
     */
    private final ConcurrentHashMap<UUID, Integer> lastDigSequence = new ConcurrentHashMap<>();

    BreakSessions(ClientBlockSync client) {
        this.client = client;
    }

    void start(Player player, UUID worldUid, int x, int y, int z) {
        cancelFor(player.getUniqueId()); // replace any previous
        sessions.put(player.getUniqueId(), new BreakSession(player.getUniqueId(), worldUid, new Vector3i(x, y, z),
                ENTITY_ID_SOURCE.getAndIncrement()));
    }

    @Nullable BreakSession get(UUID playerId) {
        return sessions.get(playerId);
    }

    boolean isEmpty() {
        return sessions.isEmpty();
    }

    List<BreakSession> snapshot() {
        return new ArrayList<>(sessions.values());
    }

    void cancelFor(UUID playerId) {
        final BreakSession session = sessions.remove(playerId);
        if (session == null) return;
        client.clearOverlay(session); // immediate, thread-safe
        // BlockDamageAbortEvent must fire on the main thread; defer if we're not on it.
        if (Bukkit.isPrimaryThread()) {
            fireDamageAbort(session);
        } else {
            Bukkit.getScheduler().runTask(
                    JavaPlugin.getProvidingPlugin(BlockBreakProgressServiceImpl.class),
                    () -> fireDamageAbort(session));
        }
    }

    private void fireDamageAbort(BreakSession session) {
        final Player player = Bukkit.getPlayer(session.getPlayerId());
        if (player == null) return;
        final World world = Bukkit.getWorld(session.getWorldUid());
        if (world == null) return;
        final Vector3i pos = session.getBlockPos();
        final Block block = world.getBlockAt(pos.getX(), pos.getY(), pos.getZ());
        Bukkit.getPluginManager().callEvent(
                new BlockDamageAbortEvent(player, block, player.getInventory().getItemInMainHand()));
    }

    /** Ends every session on this block except {@code exceptPlayerId}'s, clearing their overlays. */
    void cancelAt(UUID worldUid, int x, int y, int z, @Nullable UUID exceptPlayerId) {
        final Iterator<Map.Entry<UUID, BreakSession>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            final Map.Entry<UUID, BreakSession> entry = it.next();
            if (exceptPlayerId != null && exceptPlayerId.equals(entry.getKey())) continue;
            final BreakSession s = entry.getValue();
            if (s.getWorldUid().equals(worldUid)
                    && s.getBlockPos().getX() == x
                    && s.getBlockPos().getY() == y
                    && s.getBlockPos().getZ() == z) {
                client.clearOverlay(s);
                it.remove();
            }
        }
    }

    /** Drops a session without the abort event, for a player who is gone. */
    void forget(UUID playerId) {
        sessions.remove(playerId);
        nextAllowedProgressMillis.remove(playerId);
        lastDigSequence.remove(playerId);
    }

    /** Forgets the gate and the sequence of a player who left. Their session is cancelled separately. */
    void forgetPlayer(UUID playerId) {
        nextAllowedProgressMillis.remove(playerId);
        lastDigSequence.remove(playerId);
    }

    void recordSequence(UUID playerId, int sequence) {
        if (sequence >= 0) {
            lastDigSequence.put(playerId, sequence);
        }
    }

    int sequence(UUID playerId) {
        return lastDigSequence.getOrDefault(playerId, -1);
    }

    /** Whether the vanilla pause after a non-instant break has passed for this player. */
    boolean mayProgress(UUID playerId) {
        return nextAllowedProgressMillis.getOrDefault(playerId, 0L) <= System.currentTimeMillis();
    }

    /** Starts the vanilla pause before this player's next non-instant break. */
    void pause(UUID playerId) {
        nextAllowedProgressMillis.put(playerId, System.currentTimeMillis() + INTER_BREAK_COOLDOWN_MS);
    }

    void unpause(UUID playerId) {
        nextAllowedProgressMillis.remove(playerId);
    }
}
