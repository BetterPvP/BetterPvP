package me.mykindos.betterpvp.progression.profession.woodcutting.listener;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.punishments.PunishmentTypes;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTags;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerInteraction;
import me.mykindos.betterpvp.core.item.impl.interaction.event.TreeFellerEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.utilities.UtilBlock;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingHandler;
import me.mykindos.betterpvp.progression.profession.woodcutting.event.PlayerChopLogEvent;
import me.mykindos.betterpvp.progression.profession.woodcutting.event.PlayerStripLogEvent;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.function.DoubleUnaryOperator;


/**
 * This class's purpose is to listen for whenever a block is broken
 * and notify the WoodcuttingHandler appropriately.
 */
@BPvPListener
@CustomLog
@Singleton
public class WoodcuttingListener implements Listener {

    private final Progression progression;
    private final ClientManager clientManager;
    private final WoodcuttingHandler woodcuttingHandler;
    private final WorldBlockHandler worldBlockHandler;
    private final BlockTagManager blockTagManager;
    private final TreeFellerInteraction treeFellerInteraction;

    @Inject
    public WoodcuttingListener(Progression progression, ClientManager clientManager, WoodcuttingHandler woodcuttingHandler, WorldBlockHandler worldBlockHandler, BlockTagManager blockTagManager, TreeFellerInteraction treeFellerInteraction) {
        this.progression = progression;
        this.clientManager = clientManager;
        this.woodcuttingHandler = woodcuttingHandler;
        this.worldBlockHandler = worldBlockHandler;
        this.blockTagManager = blockTagManager;
        this.treeFellerInteraction = treeFellerInteraction;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTreeFell(TreeFellerEvent event) {
        if (event.getBlocks().isEmpty()) return;

        woodcuttingHandler.getWoodcuttingRepository().saveChoppedLog(event.getPlayer(),
                event.getInitialLogType(),
                event.getInitialLogLocation(),
                event.getBlocks().size());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakReplaceWithLootTable(BlockBreakEvent event) {
        Material blockType = event.getBlock().getType();

        if (!woodcuttingHandler.getExperiencePerWood().containsKey(blockType)) return;
        Block choppedLogBlock = event.getBlock();

        // Proceed with vanilla drop if it was placed by a player
        if (blockTagManager.isPlayerPlaced(choppedLogBlock)) {
            return;
        }

        event.setDropItems(false);
        woodcuttingHandler.processLogDropReplacement(event.getPlayer(), choppedLogBlock);

    }

    /**
     * Whenever a player breaks a block, this event will trigger and
     * 'attemptToChopLog' will handle things like: "was it a wood log type?" or
     * "how much xp will the player get (if any)"
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Material blockType = event.getBlock().getType();

        if (!woodcuttingHandler.getExperiencePerWood().containsKey(blockType)) return;

        ItemStack toolUsed = event.getPlayer().getInventory().getItemInMainHand();
        Block choppedLogBlock = event.getBlock();
        PlayerChopLogEvent chopLogEvent = new PlayerChopLogEvent(event.getPlayer(), blockType, choppedLogBlock, toolUsed);
        chopLogEvent.setTreeFeller(treeFellerInteraction.isFelling(choppedLogBlock));
        UtilServer.callEvent(chopLogEvent);

        // if the player doesn't have tree feller, then add the log that was chopped manually here
        if (chopLogEvent.getAmountChopped() <= 0) {
            chopLogEvent.setAmountChopped(1);
        }

        DoubleUnaryOperator experienceModifier = (xp) -> xp * chopLogEvent.getExperienceBonusModifier();
        woodcuttingHandler.attemptToChopLog(chopLogEvent, experienceModifier);
    }

    /**
     * Whenever a play strips a log, this event will trigger and fire the appropriate custom event
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void whenPlayerStripsALog(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.useItemInHand() == Event.Result.DENY || event.useInteractedBlock() == Event.Result.DENY) return;

        Block block = event.getClickedBlock();
        if (block == null) return;
        if (!UtilBlock.isNonStrippedLog(block.getType())) return;

        Player player = event.getPlayer();
        if (!UtilItem.isAxe(player.getInventory().getItemInMainHand())) return;

        if (worldBlockHandler.isRestoreBlock(block)) {
            event.setCancelled(true);
            return;
        }

        Client client = clientManager.search().online(event.getPlayer());
        if (client.hasPunishment(PunishmentTypes.BUILD_LOCK)) {
            event.setCancelled(true);
            return;
        }

        blockTagManager.removeBlockTag(block, BlockTags.PLAYER_MANIPULATED.getTag());
        UtilServer.runTaskLater(progression, () -> {
            if (block.getType().name().toLowerCase().contains("stripped")) {
                UtilServer.callEvent(new PlayerStripLogEvent(player, block, event.useInteractedBlock(), event.useItemInHand()));

            }
        }, 2);

    }
}
