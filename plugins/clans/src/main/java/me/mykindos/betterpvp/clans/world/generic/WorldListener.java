package me.mykindos.betterpvp.clans.world.generic;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.framework.ModuleLoadedEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import net.kyori.adventure.text.Component;
import org.apache.commons.text.WordUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.MagmaCube;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Warden;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.SlimeSplitEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;

@Singleton
@CustomLog
public class WorldListener implements Listener {

    private final ClientManager clientManager;
    private final ItemFactory itemFactory;

    /*
     * Throws out red dye everywhere when players die
     * Creates a blood splatter effect
     */
    private final HashMap<Item, Long> blood = new HashMap<>();

    @Inject
    WorldListener(ClientManager clientManager, ItemFactory itemFactory) {
        this.clientManager = clientManager;
        this.itemFactory = itemFactory;
    }

    /*
     * Stops players from lighting fires on stuff like grass, wood, etc.
     * Helps keep the map clean
     */
    @EventHandler
    public void blockFlint(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {

            Client client = clientManager.search().online(event.getPlayer());
            if (client.isAdministrating()) {
                return;
            }

            if (event.getPlayer().getInventory().getItemInMainHand().getType() == Material.FLINT_AND_STEEL) {
                Block clickedBlock = event.getClickedBlock();
                if (clickedBlock != null && clickedBlock.getType().name().contains("CANDLE")) {
                    if (clickedBlock.getBlockData() instanceof Lightable lightable) {
                        if (lightable.isLit()) {
                            event.setCancelled(true);
                            return;
                        }
                    }
                }
                if (clickedBlock != null && clickedBlock.getType() != Material.TNT && clickedBlock.getType() != Material.NETHERRACK &&
                        !clickedBlock.getType().name().contains("CANDLE")) {
                    UtilMessage.message(event.getPlayer(), "core.prefix.flint-and-steel", "clans.world.flint-and-steel-denied");
                    event.setCancelled(true);
                }
            }
        }
    }

    /*
     * Stops players from filling buckets with water or lava, and also breaks the bucket.
     */
    @EventHandler
    public void handleBucket(PlayerBucketFillEvent event) {
        event.setCancelled(true);
        UtilMessage.message(event.getPlayer(), "core.prefix.game", "clans.world.bucket-broke");
        ItemStack replacement = new ItemStack(Material.IRON_INGOT, event.getPlayer().getInventory().getItemInMainHand().getAmount() * 3);
        event.getPlayer().getInventory().setItemInMainHand(replacement);
    }


    /*
     * Prevent fall damage when landing on wool or sponge
     */
    @EventHandler
    public void onSafeFall(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
                if (Footing.isStandingOn(player, "WOOL") || Footing.isStandingOn(player, "SPONGE")) {
                    event.setCancelled(true);
                }
            }
        }
    }

    /*
     * Players were creating chest rooms at sky limit, making them a lot harder to raid.
     * This requires all forms of item storage to be placed below 200y.
     */
    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();

        BlockState state = block.getState();
        if (state instanceof Container || block.getType().name().endsWith("_MINECART")) {
            if (block.getLocation().getY() > 200 || block.getLocation() .getY() < 0) {
                UtilMessage.message(player, "core.prefix.restriction", "clans.world.restriction-y");
                event.setCancelled(true);
            }
        }

    }


    @EventHandler
    public void onBlockBurn(BlockBurnEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void onBlockIgnite(BlockIgniteEvent event) {
        if (event.getCause() != BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL) {
            event.setCancelled(true);
        }
    }

    /*
     * Stops players from opening certain inventories related to blocks,
     * Such as brewing stands, and enchanting tables.
     */
    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {

            if (event.getInventory().getType() == InventoryType.BREWING
                    || event.getInventory().getType() == InventoryType.DISPENSER
                    || event.getInventory().getType() == InventoryType.CARTOGRAPHY
                    || event.getInventory().getType() == InventoryType.LECTERN
                    || event.getInventory().getType() == InventoryType.SHULKER_BOX
                    || event.getInventory().getType() == InventoryType.SMITHING
                    || event.getInventory().getType() == InventoryType.BEACON) {

                final Client client = clientManager.search().online(player);
                if (!client.isAdministrating()) {
                    UtilMessage.message(player, "core.prefix.game", "clans.world.inventory-disabled",
                            Component.text(UtilFormat.cleanString(event.getInventory().getType().toString())));
                    event.setCancelled(true);
                }
            }

            if (event.getInventory().getType() == InventoryType.ENCHANTING || event.getInventory().getType() == InventoryType.ENDER_CHEST) {
                event.setCancelled(true);
            }
        }
    }

    /*
     * Stops crops from being trampled by mobs and players
     */
    @EventHandler
    public void soilChangePlayer(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL) {
            if (Objects.requireNonNull(event.getClickedBlock()).getType() == Material.FARMLAND) {
                event.setCancelled(true);
            }
        }
    }

    /*
     * Stops non players from passing through portals
     * When we had the nether, people would pull the boss in.
     */
    @EventHandler
    public void onPortal(EntityPortalEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void clearArmourStands(ModuleLoadedEvent event) {
        if (!event.getModuleName().equals("Clans")) return;
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof ArmorStand stand) {
                    if (!stand.isVisible()) {
                        entity.remove();
                    }
                }
            }
        }
    }

    @EventHandler
    public void onPlaceScaffold(BlockPlaceEvent event) {
        if (event.getBlock().getType() == Material.SCAFFOLDING) {
            Client client = clientManager.search().online(event.getPlayer());
            if (!client.isAdministrating()) {
                event.setCancelled(true);
            }
        }
    }

    /*
     * Stops players from placing certain types of blocks
     * as well as turns wooden doors into iron doors (to stop door hitting)
     */
    @EventHandler
    public void onBlockCancelPlace(BlockPlaceEvent event) {

        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        Block block = event.getBlock();

        Client client = clientManager.search().online(player);
        if (!client.isAdministrating()) {
            // maybe load from config later
            if (block.getType().name().contains("OBSIDIAN") || block.getType() == Material.BEDROCK || block.getType() == Material.WATER_BUCKET
                    || block.getType() == Material.SPAWNER || block.getType() == Material.COBWEB
                    || block.getType() == Material.BREWING_STAND || block.getType().name().contains("_BED")) {
                UtilMessage.message(player, "core.prefix.server", "clans.world.place-denied",
                        Component.text(WordUtils.capitalizeFully(block.getType().toString().replace("_", " "))));
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void pistonSlimeExtend(BlockPistonExtendEvent event) {
        if (event.isCancelled()) return;
        if (event.getBlocks().stream().anyMatch(BlockKinds::isStickyBlock)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void pistonSlimeRetract(BlockPistonRetractEvent event) {
        if (event.isCancelled()) return;
        if (event.getBlocks().stream().anyMatch(BlockKinds::isStickyBlock)) {
            event.setCancelled(true);
        }
    }

    /**
     * Prevent players setting a new spawn
     *
     * @param event event
     */
    @EventHandler
    public void disableBeds(PlayerInteractEvent event) {
        if (event.getClickedBlock() != null && event.getAction().isRightClick()) {
            if (event.getClickedBlock().getType().name().contains("_BED")) {
                event.setCancelled(true);
            }
        }
    }

    /*
     * Stops potions from being brewed (via auto brew methods)
     */
    @EventHandler
    public void onBrew(BrewEvent event) {
        event.setCancelled(true);
    }

    /*
     * Updates the names of items that are picked up from the ground (sets there name to be yellow from white)
     * Other than enchanted armour
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player) {
            final ItemStack itemStack = event.getItem().getItemStack();
            final ItemStack result = itemFactory.convertItemStack(itemStack).orElse(itemStack);
            event.getItem().setItemStack(result);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSpawnItem(ItemSpawnEvent event) {
        final ItemStack itemStack = event.getEntity().getItemStack();
        final ItemStack result = itemFactory.convertItemStack(itemStack).orElse(itemStack);
        event.getEntity().setItemStack(result);
    }

    /*
     * Stops magma cubes from splitting
     */
    @EventHandler
    public void onMagmaSplit(SlimeSplitEvent event) {
        if (event.getEntity() instanceof MagmaCube) {
            event.setCancelled(true);
        }
    }


    @EventHandler
    public void onDeath(PlayerDeathEvent event) {

        for (int i = 0; i < 10; i++) {
            final Item item = event.getEntity().getWorld().dropItem(event.getEntity().getEyeLocation(), new ItemStack(Material.RED_DYE, 1));
            item.setVelocity(new Vector((Math.random() - 0.5D) * 0.5, Math.random() * 0.5, (Math.random() - 0.5D) * 0.5));
            item.setPickupDelay(Integer.MAX_VALUE);
            blood.put(item, System.currentTimeMillis());
        }

    }

    @EventHandler
    public void onBlockPickup(InventoryPickupItemEvent event) {
        if (!blood.containsKey(event.getItem())) return;
        event.setCancelled(true);
    }

    /*
     * Makes sure the blood items get removed after 500 milliseconds
     */
    @UpdateEvent(delay = 500)
    public void cleanBlood() {
        if (blood.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<Item, Long>> it = blood.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Item, Long> next = it.next();
            if (UtilTime.elapsed(next.getValue(), 500)) {
                next.getKey().remove();
                it.remove();
            }
        }
    }

    /*
     * Stops ground items from being destroyed from things like lava, fire, lightning, etc.
     */
    @EventHandler
    public void itemDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Item) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPhantomSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) {
            if (event.getEntityType() == EntityType.PHANTOM) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onDamageWarden(DamageEvent event) {
        if (event.getDamagee() instanceof Warden) {
            event.setKnockback(false);
        }
    }

    @EventHandler
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!(event.getEntity() instanceof Minecart minecart)) return;
        minecart.setDerailedVelocityMod(new Vector(0, 0, 0));
        minecart.setFlyingVelocityMod(new Vector(0, 0,0 ));
    }

}
