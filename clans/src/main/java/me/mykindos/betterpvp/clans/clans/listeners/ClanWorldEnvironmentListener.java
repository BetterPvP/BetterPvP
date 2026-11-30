package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.Zones;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Bee;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The world around the clans: leaves, falling blocks, mob and bee spawns, bubble columns, buckets, ore drops, and the
 * chunk tags each clan's land carries.
 */
@Singleton
public class ClanWorldEnvironmentListener extends ClanListener {

    private final BlockTagManager blockTagHandler;
    private final ZoneManager zoneManager;
    private final TypedConfig<ClaimRulesConfig> claimRulesConfig;
    private final WorldBlockHandler worldBlockHandler;
    private final ConcurrentLinkedQueue<Clan> clanPdcQueue = new ConcurrentLinkedQueue<>();

    @Inject
    ClanWorldEnvironmentListener(ClanManager clanManager, ClientManager clientManager, BlockTagManager blockTagHandler,
                                 ZoneManager zoneManager, TypedConfig<ClaimRulesConfig> claimRulesConfig,
                                 WorldBlockHandler worldBlockHandler) {
        super(clanManager, clientManager);
        this.blockTagHandler = blockTagHandler;
        this.zoneManager = zoneManager;
        this.claimRulesConfig = claimRulesConfig;
        this.worldBlockHandler = worldBlockHandler;
    }

    /*
     * Stops leaf decay in admin clan territory
     */
    @EventHandler
    public void stopLeafDecay(final LeavesDecayEvent event) {
        if (Bukkit.getOnlinePlayers().isEmpty()) {
            event.setCancelled(true);
            return;
        }
        if (this.zoneManager.hasTagAt(event.getBlock().getLocation(), Zones.NO_BUILD) || blockTagHandler.isPlayerPlaced(event.getBlock())) {
            event.setCancelled(true);
        }

        final BlockData data = event.getBlock().getBlockData();
        // Persistent (player-placed) leaves should never decay
        if (data instanceof Leaves leaves && leaves.isPersistent()) {
            event.setCancelled(true);
        }

    }

    @EventHandler
    public void onFallingBlockSpawn(final EntityChangeBlockEvent event) {
        if (event.getEntityType() == EntityType.FALLING_BLOCK) {
            final Optional<Clan> clanOptional = this.clanManager.getClanByLocation(event.getBlock().getLocation());
            if (clanOptional.isPresent()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (event.getEntity() instanceof Player) {
            return;
        }

        if (event.getBlock().getType() == Material.FARMLAND && event.getTo() == Material.DIRT) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBedDrop(final ItemSpawnEvent event) {
        if (event.getEntity().getItemStack().getType() == Material.RED_BED) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onMobSpawnInClaim(final CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) {
            final Optional<Clan> clanOptional = this.clanManager.getClanByLocation(event.getLocation());
            if (clanOptional.isPresent()) {
                event.setCancelled(true);
            }
        } else if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.EGG) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onMoveBubbleColumn(final PlayerMoveEvent event) {
        if (claimRulesConfig.get().isAllowBubbleColumns()) {
            return;
        }

        final Block block = event.getPlayer().getLocation().getBlock();
        if (block.getType() != Material.BUBBLE_COLUMN) {
            return;
        }
        final Clan clan = this.clanManager.getClanByLocation(event.getPlayer().getLocation()).orElse(null);
        if (clan == null) {
            return;
        }

        final Clan playerClan = this.clanManager.getClanByPlayer(event.getPlayer()).orElse(null);
        if ((playerClan != null && !clan.equals(playerClan))) {
            for (int i = 0; i < 100; i++) {
                final Block newBlock = block.getLocation().add(0, block.getY() - i, 0).getBlock();
                if (newBlock.getType() == Material.SOUL_SAND || newBlock.getType() == Material.MAGMA_BLOCK) {
                    this.worldBlockHandler.addRestoreBlock(newBlock, Material.STONE, 15_000);
                    break;
                }
            }

        }
    }

    @EventHandler
    public void onWaterPlace(PlayerInteractEvent event) {
        if (event.getItem() == null) return;
        if (!event.getItem().getType().equals(Material.WATER_BUCKET)) return;
        final Client client = this.clientManager.search().online(event.getPlayer());
        if (client.isAdministrating()) return;

        event.setUseItemInHand(Event.Result.DENY);
        event.getPlayer().getInventory().remove(Material.WATER_BUCKET);
        UtilMessage.message(event.getPlayer(), "core.prefix.clans", "clans.world.bucket-broke-styled", Component.text("Bucket", NamedTextColor.YELLOW));
    }

    @EventHandler
    public void onLavaPlace(PlayerInteractEvent event) {
        if (event.getItem() == null) return;
        if (!event.getItem().getType().equals(Material.LAVA_BUCKET)) return;
        final Client client = this.clientManager.search().online(event.getPlayer());
        if (client.isAdministrating()) return;

        event.setUseItemInHand(Event.Result.DENY);
        event.getPlayer().getInventory().remove(Material.LAVA_BUCKET);
        UtilMessage.message(event.getPlayer(), "Clans", "Your <yellow>Bucket</yellow> broke!");
    }

    @EventHandler
    public void onBeeSpawn(CreatureSpawnEvent event) {
        if (event.getEntityType() == EntityType.BEE) {
            if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) {
                event.setCancelled(true);
                return;
            } else if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG || event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.BEEHIVE) {
                Bee bee = (Bee) event.getEntity();
                bee.setCustomNameVisible(false);
                bee.customName(Component.text("Bee", NamedTextColor.YELLOW));
                bee.setRemoveWhenFarAway(false);
                bee.setPersistent(true);
                Objects.requireNonNull(bee.getAttribute(Attribute.MAX_HEALTH)).setBaseValue(50.0);
                bee.setHealth(50.0);
            }
        }
    }

    @EventHandler
    public void onSnowGolemSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.BUILD_SNOWMAN) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBreakBeeNest(BlockBreakEvent event) {
        if (event.getBlock().getType() == Material.BEE_NEST) {

            event.setCancelled(true);
            event.getBlock().setType(Material.AIR);
        }
    }

    @EventHandler
    public void onBlockGrow(BlockGrowEvent event) {
        if (this.zoneManager.hasTagAt(event.getBlock().getLocation(), Zones.NO_BUILD)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBeeNestSpawn(StructureGrowEvent event) {
        event.getBlocks().removeIf(block -> block.getType() == Material.BEE_NEST);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void handleOreReplacements(BlockDropItemEvent event) {
        BlockState block = event.getBlockState();
        if (block.getType() == Material.COPPER_ORE || block.getType() == Material.DEEPSLATE_COPPER_ORE) {
            final ItemStack stack = new ItemStack(Material.LEATHER, 1);
            event.getItems().clear();

            Item item = block.getWorld().dropItemNaturally(block.getLocation(), stack);
            event.getItems().add(item);
        } else if (block.getType() == Material.GILDED_BLACKSTONE) {
            final ItemStack stack = new ItemStack(Material.NETHERITE_INGOT, 1);
            event.getItems().clear();

            Item item = block.getWorld().dropItemNaturally(block.getLocation(), stack);
            event.getItems().add(item);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (event.getWorld().getName().equalsIgnoreCase(BPvPWorld.MAIN_WORLD_NAME)) {

            clanPdcQueue.addAll(clanManager.getObjects().values());

        }
    }

    @UpdateEvent(delay = 100)
    public void updateChunkPdcSlowly() {
        if (clanPdcQueue.isEmpty()) return;
        if (Bukkit.getWorld(BPvPWorld.MAIN_WORLD_NAME) == null) return;

        Clan clan = clanPdcQueue.poll();
        if (clan == null || clan.getTerritory().isEmpty()) return;

        ClanCore core = clan.getCore();
        if (core.getPosition() != null) {
            core.removeBlock();
            core.placeBlock();
        }

        clan.getTerritory().forEach(clanTerritory -> {
            Chunk chunk = clanTerritory.getWorldChunk();
            chunk.getPersistentDataContainer().set(ClansNamespacedKeys.CLAN, PersistentDataType.LONG, clan.getId());
        });
    }
}
