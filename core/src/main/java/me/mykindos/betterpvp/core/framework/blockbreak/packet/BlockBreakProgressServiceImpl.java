package me.mykindos.betterpvp.core.framework.blockbreak.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.util.Vector3i;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import io.papermc.paper.event.block.BlockBreakProgressUpdateEvent;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.block.SmartBlockBreakOverride;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.block.SmartBlockOverrides;
import me.mykindos.betterpvp.core.framework.blockbreak.ToolMiningSpeed;
import me.mykindos.betterpvp.core.framework.blockbreak.resolver.BlockBreakResolver;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockBreakProperties;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalDouble;
import java.util.UUID;

/**
 * Drives all block-break sessions. Lifecycle:
 * <ol>
 *   <li>Player presses left click → client sends {@code START_DIGGING}.</li>
 *   <li>{@link DigPacketListener} (netty thread) cancels the packet so vanilla never runs,
 *       inserts a session <i>immediately</i>, and schedules {@link BlockDamageEvent}
 *       dispatch on the main thread.</li>
 *   <li>{@link #tick()} runs every server tick on the main thread, advances
 *       progress on each session, sends animation deltas, and breaks blocks
 *       that reach 100% via {@link Player#breakBlock(Block)} — which fires
 *       {@code BlockBreakEvent} natively, applies tool damage, plays break
 *       sounds, and drops items respecting tool tier.</li>
 *   <li>{@code CANCELLED_DIGGING} (release / target change) clears the session
 *       and the overlay <i>immediately on the netty thread</i> — no tick wait —
 *       so a quick tap doesn't leave a lingering destruction stage.</li>
 * </ol>
 *
 * The session state lives in {@link BreakSessions}, the instant-break maths in {@link InstantBreakOracle} and every
 * packet to the client in {@link ClientBlockSync}. A finished dig breaks through {@link BreakCompletion}, and a
 * break predicted instant on the packet thread is committed by {@link PredictedBreaks}. Bukkit event firing and {@link Block} mutation happen here,
 * exclusively on the main thread.
 */
@SuppressWarnings("ALL")
@CustomLog
@BPvPListener
@Singleton
public class BlockBreakProgressServiceImpl implements BlockBreakProgressService, Listener {

    private final BlockBreakResolver resolver;
    private final SmartBlockFactory smartBlockFactory;
    private final ClientBlockSync client = new ClientBlockSync();
    private final BreakSessions sessions = new BreakSessions(client);
    private final InstantBreakOracle oracle;
    private final BreakCompletion completion;

    @Inject
    BlockBreakProgressServiceImpl(BlockBreakResolver resolver, SmartBlockFactory smartBlockFactory) {
        this.resolver = resolver;
        this.smartBlockFactory = smartBlockFactory;
        this.oracle = new InstantBreakOracle(resolver, smartBlockFactory);
        this.completion = new BreakCompletion(smartBlockFactory, sessions, client);
        final PredictedBreaks predicted = new PredictedBreaks(this, sessions, oracle, client, completion,
                smartBlockFactory);
        PacketEvents.getAPI().getEventManager().registerListener(
                new DigPacketListener(this, predicted, sessions, oracle, client), PacketListenerPriority.HIGH);
    }

    @Override
    public void startSession(@NotNull Player player, @NotNull UUID worldUid, int x, int y, int z) {
        sessions.start(player, worldUid, x, y, z);
    }

    @Override
    public void cancelSessionFor(@NotNull UUID playerId) {
        sessions.cancelFor(playerId);
    }

    @Override
    public void cancelSessionsAt(@NotNull UUID worldUid, int x, int y, int z) {
        sessions.cancelAt(worldUid, x, y, z, null);
    }

    @Override
    public void cancelSessionsAt(@NotNull UUID worldUid, int x, int y, int z, @NotNull UUID exceptPlayerId) {
        sessions.cancelAt(worldUid, x, y, z, exceptPlayerId);
    }

    @UpdateEvent(delay = 50) // 1 server tick
    public void tick() {
        if (sessions.isEmpty()) return;

        for (BreakSession session : sessions.snapshot()) {
            tickOne(session);
        }
    }

    private void tickOne(BreakSession session) {
        final Player player = Bukkit.getPlayer(session.getPlayerId());
        if (player == null || !player.isOnline()) {
            sessions.forget(session.getPlayerId());
            return;
        }

        if (player.getGameMode() == GameMode.ADVENTURE) {
            cancelSessionFor(session.getPlayerId());
            return;
        }

        final World world = Bukkit.getWorld(session.getWorldUid());
        if (world == null) {
            cancelSessionFor(session.getPlayerId());
            return;
        }

        final Vector3i pos = session.getBlockPos();
        final Block block = world.getBlockAt(pos.getX(), pos.getY(), pos.getZ());

        final ItemStack held = player.getInventory().getItemInMainHand();

        // Resolve the merged SmartBlock override (own-fields ∘ Nexo Breakable defaults),
        // breakability/speed, and smart-block status. These depend only on the block's
        // BlockData (the held item already ends the session on change), so we memoize
        // them on the session and recompute only when the BlockData changes — Vein Echo
        // respawn, falling block landing, turning to AIR, etc. Without this the whole
        // chain (incl. an O(n) Oraxen registry scan) ran every tick per dig.
        // Nexo blocks often appear as AIR or BARRIER, so we must not rely on getType().
        final BlockData blockData = block.getBlockData();
        if (!session.isResolvedFor(blockData)) {
            // The block under an active session changed (a degrade-chain step via setType, a Vein Echo respawn,
            // a falling block landing, etc.). When this isn't the session's first resolve, the dig is effectively
            // starting on a new block in place, so re-fire BlockDamageEvent — listeners that gate the *start* of
            // mining (block protection, unbreakable resource-node stages) get the same chance to cancel they would
            // on a fresh dig. A cancel ends the session; otherwise the destruction progress restarts from zero.
            final boolean blockChanged = session.getResolvedFor() != null && !block.getType().isAir();
            final SmartBlockBreakOverride resolvedOverride =
                    SmartBlockOverrides.resolve(smartBlockFactory, block, player, held);
            final boolean smart = !block.getType().isAir() && smartBlockFactory.isSmartBlock(block);
            session.cacheResolve(blockData, resolvedOverride, smart);
            if (blockChanged) {
                final BlockDamageEvent damage = new BlockDamageEvent(player, block, session.getFace(), held, false);
                Bukkit.getPluginManager().callEvent(damage);
                if (damage.isCancelled()) {
                    cancelSessionFor(session.getPlayerId());
                    return;
                }
                session.setProgress(0.0);
                session.setLastStageSent(-1);
                client.clearOverlay(session);
            }
        }

        final SmartBlockBreakOverride smartOverride = session.getCachedSmartOverride();
        final OptionalDouble smartHardness = smartOverride.hardness();

        if (smartHardness.isEmpty() && block.getType().isAir()) {
            return;
        }

        // Lazily resolve props *after* the air guard so its ordering (and any global
        // rule that matches AIR) is preserved exactly. Cached per BlockData alongside
        // the override; cleared whenever the override cache is recomputed.
        BlockBreakProperties props = session.getCachedProps();
        if (props == null) {
            props = resolver.resolve(player, block, held);
            session.setCachedProps(props);
        }
        if (!props.isBreakable()) {
            cancelSessionFor(session.getPlayerId());
            return;
        }

        final float hardness = smartHardness.isPresent()
                ? (float) smartHardness.getAsDouble()
                : block.getType().getHardness();
        if (hardness < 0f) {
            cancelSessionFor(session.getPlayerId());
            return;
        }

        // Unconditional instant breaks (Wiki "Breaking → Instant breaking"):
        //   - Hardness 0 blocks (grass, flowers, fire, etc.) — speed/0 = ∞ trumps any penalty.
        //   - Creative mode, except with non-mining items the wiki lists explicitly.
        // Bypass progress accumulation entirely so we don't leave a session that drips progress
        // when the client doesn't continuously send digging packets (creative single-click).
        final boolean allowed = sessions.mayProgress(session.getPlayerId());
        if (hardness == 0f || InstantBreakOracle.isCreativeInstant(player, held)) {
            if (!session.isCachedIsSmartBlock()) {
                oracle.record(block.getType(), held.getType(), true);
            }
            if (allowed) completion.complete(player, block, session, true);
            return;
        }

        final double basePerTick =
                (double) props.getBreakSpeed() / (ToolMiningSpeed.VANILLA_TICK_DIVISOR * hardness);

        // Player-state modifiers are multiplicative on damage per tick (Wiki "Breaking → Calculation").
        final double progressPerTick = basePerTick * InstantBreakOracle.playerStateMultiplier(player);

        // Wiki "Breaking": damage ≥ 1 in a single tick = instant break. progressPerTick is exactly that
        // damage value in our scaled units, so this check is equivalent to speedMultiplier > 30 * hardness.
        final boolean instant = progressPerTick >= 1.0;

        // Seed the netty-readable verdict cache from the authoritative resolve so a
        // repeat of this (block, tool) can be predicted instantly on the packet
        // thread. Storing the false case too lets a no-longer-instant key (lost
        // Haste, swapped tool tier) stop being mispredicted after one block.
        if (!session.isCachedIsSmartBlock()) {
            oracle.record(block.getType(), held.getType(), instant);
        }

        // Vanilla 6-tick post-completion delay. Successful instant breaks don't arm the
        // cooldown (so chains run freely), but a failed instant break does — the gate then
        // throttles the retry loop on listener-cancelled breaks.
        if (!sessions.mayProgress(session.getPlayerId())) {
            return;
        }

        session.setProgress(session.getProgress() + progressPerTick);

        // Provider-specific break-progress HUD (action bar overlay for Nexo/Oraxen blocks;
        // no-op for vanilla, which already shows the destruction-stage overlay).
        if (session.isCachedIsSmartBlock()) {
            smartBlockFactory.displayBreakProgress(player, block, Math.min(1.0, session.getProgress()));
        }

        if (session.getProgress() >= 1.0) {
            completion.complete(player, block, session, instant);
            return;
        }

        final int stage = Math.min(9, Math.max(0, (int) Math.floor(session.getProgress() * 10)));
        if (stage != session.getLastStageSent()) {
            session.setLastStageSent(stage);
            client.showStage(world, pos, session.getAnimationEntityId(), (byte) stage);
            // Notify Paper-aware plugins that progress advanced. Already on main thread.
            Bukkit.getPluginManager().callEvent(new BlockBreakProgressUpdateEvent(
                    block, (float) Math.min(1.0, session.getProgress()), player));
        }
    }

    /**
     * Main-thread companion to START_DIGGING: fires {@link BlockDamageEvent} and
     * honors {@code instaBreak} by completing the break right away. Skips work if
     * the player already cancelled the session before this scheduled task ran.
     */
    void dispatchBlockDamage(Player player, Vector3i pos, BlockFace face) {
        final BreakSession session = sessions.get(player.getUniqueId());
        if (session == null) return; // already cancelled
        if (session.getBlockPos().getX() != pos.getX()
                || session.getBlockPos().getY() != pos.getY()
                || session.getBlockPos().getZ() != pos.getZ()) {
            return; // player retargeted between schedule and run
        }
        session.setFace(face); // remember for re-fired BlockDamageEvents when the block changes mid-session

        final World world = Bukkit.getWorld(session.getWorldUid());
        if (world == null) return;
        final Block block = world.getBlockAt(pos.getX(), pos.getY(), pos.getZ());
        final ItemStack held = player.getInventory().getItemInMainHand();

        final BlockDamageEvent damage = new BlockDamageEvent(player, block, face, held, false);
        Bukkit.getPluginManager().callEvent(damage);

        if (damage.isCancelled()) {
            cancelSessionFor(player.getUniqueId());
            return;
        }

        if (damage.getInstaBreak()) {
            completion.complete(player, block, session, true);
            return;
        }

        // Collapse the second scheduler hop: instead of waiting for the next
        // @UpdateEvent tick to first touch this session, advance it once right
        // now. An instant break (progressPerTick ≥ 1) completes here — same tick
        // the dig was dispatched — instead of one tick later; a non-instant break
        // just gets its first progress increment early and continues normally.
        tickOne(session);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        final UUID playerId = event.getPlayer().getUniqueId();
        cancelSessionFor(playerId);
        sessions.forgetPlayer(playerId);
    }

    @EventHandler
    public void onItemHeldChange(PlayerItemHeldEvent event) {
        cancelSessionFor(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        client.stopClientSideBreaking(event.getPlayer());
    }
}
