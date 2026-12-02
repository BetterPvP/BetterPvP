package me.mykindos.betterpvp.core.framework.blockbreak.packet;

import com.github.retrooper.packetevents.util.Vector3i;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

/**
 * Commits, on the main thread, a break the packet thread already showed the client as done, or takes it back when
 * the break turns out not to be instant or not allowed.
 */
final class PredictedBreaks {

    private final BlockBreakProgressServiceImpl service;
    private final BreakSessions sessions;
    private final InstantBreakOracle oracle;
    private final ClientBlockSync client;
    private final BreakCompletion completion;
    private final SmartBlockFactory smartBlockFactory;

    PredictedBreaks(BlockBreakProgressServiceImpl service, BreakSessions sessions, InstantBreakOracle oracle,
                    ClientBlockSync client, BreakCompletion completion, SmartBlockFactory smartBlockFactory) {
        this.service = service;
        this.sessions = sessions;
        this.oracle = oracle;
        this.client = client;
        this.completion = completion;
        this.smartBlockFactory = smartBlockFactory;
    }

    /**
     * Main-thread authoritative completion for a netty-thread prediction. Checks again that the
     * break is actually allowed (the world might have changed, listeners might cancel) and either
     * commits the break or restores the client's view of the original block state.
     */
    void commit(Player player, UUID worldUid, Vector3i pos, BlockFace face) {
        final World world = Bukkit.getWorld(worldUid);
        if (world == null) {
            return; // can't restore anyway; client will resync on chunk reload
        }
        final Block block = world.getBlockAt(pos.getX(), pos.getY(), pos.getZ());
        final int sequence = sessions.sequence(player.getUniqueId());

        // If the block already changed (e.g. another player broke it, falling block landed),
        // our prediction matched reality — just settle the sequence and bail.
        if (block.getType().isAir()) {
            sessions.unpause(player.getUniqueId());
            client.ackSequence(player, sequence);
            return;
        }

        final ItemStack held = player.getInventory().getItemInMainHand();

        // The netty predicate is a cheap cached guess; a stale entry (e.g. player lost
        // Haste since the cache was seeded) must NOT be allowed to instant-break a block
        // that should take time. resolve also caches its answer, so a misprediction
        // corrects itself after one block.
        final InstantBreakOracle.Decision decision = oracle.resolve(player, block, held);
        if (decision == InstantBreakOracle.Decision.UNBREAKABLE) {
            client.restoreAndAck(player, block, sequence);
            return;
        }
        if (decision == InstantBreakOracle.Decision.NOT_INSTANT) {
            // Not actually instant — undo the speculative AIR and fall back to the
            // normal progress-driven session so the player mines it legitimately.
            client.restoreAndAck(player, block, sequence);
            sessions.start(player, worldUid, pos.getX(), pos.getY(), pos.getZ());
            Bukkit.getScheduler().runTask(
                    JavaPlugin.getProvidingPlugin(BlockBreakProgressServiceImpl.class),
                    () -> service.dispatchBlockDamage(player, pos, face));
            return;
        }

        // Creative follows vanilla's creative-destroy path, which is a shorter sequence than survival's:
        // ServerPlayerGameMode fires the left-click interact and then destroys, and never fires BlockDamageEvent -
        // that one belongs to survival digging, which creative skips entirely.
        final boolean creative = player.getGameMode() == GameMode.CREATIVE;

        if (!creative) {
            final BlockDamageEvent damage = new BlockDamageEvent(player, block, face, held, true);
            Bukkit.getPluginManager().callEvent(damage);

            if (damage.isCancelled()) {
                client.restoreAndAck(player, block, sequence);
                return;
            }
        }

        // A cancelled left-click stops a survival dig, but must not stop a creative destroy. Every creative break
        // comes through this path (creative is always predicted instant), and this same event is what the zone system
        // reads as an INTERACT - so a zone that denies interacting, as a resource node does, would otherwise swallow
        // the destroy before BlockBreakEvent was ever raised. Breaking is decided by the break event; let it get there
        // and answer for itself.
        final PlayerInteractEvent interact = new PlayerInteractEvent(player, Action.LEFT_CLICK_BLOCK, held, block, face);
        if (!interact.callEvent() && !creative) {
            client.restoreAndAck(player, block, sequence);
            return;
        }

        // breakBlock handles both the post-break ack and the fail-restore+ack.
        if (!completion.breakBlock(player, block, smartBlockFactory.isSmartBlock(block), sequence)) {
            return;
        }

        // Successful instant break: clear any cooldown, cancel anyone else digging this block.
        sessions.unpause(player.getUniqueId());
        sessions.cancelAt(world.getUID(), pos.getX(), pos.getY(), pos.getZ(), null);
    }
}
