package me.mykindos.betterpvp.core.block.custom;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.block.SmartBlock;
import me.mykindos.betterpvp.core.block.SmartBlockInstance;
import me.mykindos.betterpvp.core.block.SmartBlockInteractEvent;
import me.mykindos.betterpvp.core.block.SmartBlockInteractionService;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.NotePlayEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Player and world interaction with pack-drawn smart blocks: clicks reach the block's own handling, their items place
 * them, and custom note blocks never change state, play or move.
 * <p>
 * A left click reaches the block from two places. The block-break framework takes survival dig packets before vanilla
 * sees them, so a survival left click never raises a {@code LEFT_CLICK_BLOCK} interact: it only starts a dig, which
 * raises {@link BlockDamageEvent}. Creative clicks do raise the interact, but the framework destroys the block after it
 * even when the interact is cancelled. So a left click is passed on from either event, at most once a tick, and a left
 * click the block takes as its own (a pedestal handing back an item) stops the dig or the creative destroy. A dig is
 * only a left click on a block that {@linkplain SmartBlock#takesLeftClicks() takes them}: anything else is simply dug.
 */
@Singleton
public class PackSmartBlockInteractionService implements SmartBlockInteractionService, Listener {

    private final PackSmartBlockFactory factory;
    private final NoteBlockStates states;
    private final ItemFactory itemFactory;
    private final Map<UUID, LeftClick> leftClicks = new HashMap<>();

    @Inject
    PackSmartBlockInteractionService(PackSmartBlockFactory factory, NoteBlockStates states, ItemFactory itemFactory) {
        this.factory = factory;
        this.states = states;
        this.itemFactory = itemFactory;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        final Player player = event.getPlayer();
        final Block clicked = event.getClickedBlock();
        final Optional<SmartBlockInstance> instance = factory.from(clicked);
        if (instance.isPresent()) {
            final SmartBlockInstance block = instance.get();
            final boolean handled = event.getAction() == Action.LEFT_CLICK_BLOCK
                    ? leftClick(player, block)
                    : click(player, block, event.getAction());
            if (handled) {
                event.setCancelled(true);
                return;
            }
            if (block.getType() instanceof FurnitureBlock) {
                return;
            }
            // A custom note block never cycles its note, but blocks can still be placed against it.
            event.setUseInteractedBlock(Event.Result.DENY);
        }
        tryPlace(event, player, clicked);
    }

    /**
     * The start of a survival dig, which is the only sign of a survival left click (see the class comment). A left
     * click the block takes stops the dig, so the block doesn't start breaking under it. Blocks that have no use for a
     * left click don't hear about the dig, so swinging at someone else's furniture neither plays its click nor raises a
     * denied interaction on every swing.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(BlockDamageEvent event) {
        factory.from(event.getBlock()).filter(block -> block.getType().takesLeftClicks()).ifPresent(block -> {
            if (leftClick(event.getPlayer(), block)) {
                event.setCancelled(true);
            }
        });
    }

    /**
     * Whether the click was stopped or taken by the block.
     */
    private boolean click(Player player, SmartBlockInstance block, Action action) {
        return !new SmartBlockInteractEvent(player, block, action).callEvent()
                || block.getType().handleClick(block, player, action);
    }

    /**
     * A left click on a block, passed on once a tick however many events report it, since a dig can raise both the
     * damage and the interact event.
     */
    private boolean leftClick(Player player, SmartBlockInstance block) {
        final int tick = Bukkit.getCurrentTick();
        final LeftClick last = leftClicks.get(player.getUniqueId());
        if (last != null && last.tick() == tick && last.block().equals(block.getHandle())) {
            return last.handled();
        }
        final boolean handled = click(player, block, Action.LEFT_CLICK_BLOCK);
        leftClicks.put(player.getUniqueId(), new LeftClick(block.getHandle(), tick, handled));
        return handled;
    }

    /**
     * Whether the player's left click on this block this tick was taken by the block, so breaking it must wait.
     */
    private boolean tookLeftClick(Player player, Block handle) {
        final LeftClick last = leftClicks.get(player.getUniqueId());
        return last != null && last.handled() && last.tick() == Bukkit.getCurrentTick() && last.block().equals(handle);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        leftClicks.remove(event.getPlayer().getUniqueId());
    }

    private record LeftClick(Block block, int tick, boolean handled) {
    }

    private void tryPlace(PlayerInteractEvent event, Player player, Block clicked) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getBlockFace() == null) {
            return;
        }
        final ItemStack held = player.getInventory().getItemInMainHand();
        final Optional<ItemInstance> item = itemFactory.fromItemStack(held);
        if (item.isEmpty() || !(item.get().getBaseItem() instanceof PlacesBlock places)) {
            return;
        }
        final Optional<SmartBlock> type = factory.byBlockId(places.getBlockId());
        if (type.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        final Block target = PackSmartBlockFactory.placementTarget(clicked, event.getBlockFace());
        if (factory.place(player, type.get(), target, held, clicked).isPresent()) {
            player.swingMainHand();
            if (player.getGameMode() != GameMode.CREATIVE) {
                held.subtract();
            }
        }
    }

    /**
     * A vanilla break of a pack-drawn block, such as a staff member in creative, takes the whole block with it and
     * drops its item instead of a note block. A break straight after a left click the block took doesn't happen.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        final Block block = event.getBlock();
        if (tookLeftClick(event.getPlayer(), block)) {
            // A creative left click the block took as its own, such as taking an item off a pedestal
            event.setCancelled(true);
            return;
        }
        if (factory.isBreaking(block) || block.getType() != Material.NOTE_BLOCK && block.getType() != Material.BARRIER) {
            return;
        }
        factory.from(block).ifPresent(instance -> {
            event.setCancelled(true);
            factory.breakBlock(event.getPlayer(), instance);
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onNotePlay(NotePlayEvent event) {
        if (isCustom(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPhysics(BlockPhysicsEvent event) {
        if (event.getBlock().getType() == Material.NOTE_BLOCK && isCustom(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (anyCustom(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (anyCustom(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isCustom);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isCustom);
    }

    private boolean anyCustom(List<Block> blocks) {
        return blocks.stream().anyMatch(this::isCustom);
    }

    private boolean isCustom(Block block) {
        return states.blockOf(block.getBlockData()).isPresent();
    }

}
