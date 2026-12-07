package me.mykindos.betterpvp.core.item.component.impl.uuid;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;

import java.util.List;
import java.util.Objects;

/** Follows unique items through inventory clicks, hoppers and pickups, and keeps them out of fuel slots and clones. */
@Singleton
@CustomLog
public class UuidInventoryListener implements Listener {

    private final Core core;
    private final ItemFactory itemFactory;
    private final ItemTrail itemTrail;
    private final UUIDController controller;
    private final UuidItemTrail trail;

    @Inject
    UuidInventoryListener(Core core, ItemFactory itemFactory, ItemTrail itemTrail, UUIDController controller,
                          UuidItemTrail trail) {
        this.core = core;
        this.itemFactory = itemFactory;
        this.itemTrail = itemTrail;
        this.controller = controller;
        this.trail = trail;
    }

    /**
     * Tracks when an item has the picked up action. Needed, as if a player exits the inventory while holding an item in the cursor, not further event is fired
     *
     * @param event The event
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryPickup(InventoryClickEvent event) {
        if (event.isCancelled()) return;
        if (event.getWhoClicked() instanceof Player player) {
            if (event.getAction().name().contains("PICKUP")) {
                trail.pickedUp(player, event.getClickedInventory(), event.getCurrentItem());
            }
        }
    }

    /**
     * Tracks when an item is placed in an inventory.
     *
     * @param event The event
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryMove(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            if (event.getAction().name().contains("PLACE") && !event.getSlotType().equals(InventoryType.SlotType.FUEL) && event.getClickedInventory() != null) {
                trail.placeItemLogic(player, Objects.requireNonNull(event.getClickedInventory()), event.getCursor());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventorySwapWithCursor(InventoryClickEvent event) {
        if (event.isCancelled()) return;
        if (event.getWhoClicked() instanceof Player player) {
            if (event.getAction().equals(InventoryAction.SWAP_WITH_CURSOR)) {
                if (!event.getSlotType().equals(InventoryType.SlotType.FUEL)) {
                    //cannot place an UUIDItem in a fuel slot
                    trail.placeItemLogic(player, Objects.requireNonNull(event.getClickedInventory()), event.getCursor());
                }

                //now do pickup logic
                trail.pickedUp(player, event.getClickedInventory(), event.getCurrentItem());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryHotbar(InventoryClickEvent event) {
        if (event.isCancelled()) return;
        if (event.getWhoClicked() instanceof Player player) {
            if (event.getAction().name().contains("HOTBAR")) {
                if (!Objects.requireNonNull(event.getClickedInventory()).getType().equals(InventoryType.PLAYER)) {
                    trail.processRetrieveItem(player, event.getClickedInventory(), event.getCurrentItem());
                    UtilServer.runTaskLater(core, false, () -> trail.processStoreItemInSlot(player, event.getClickedInventory(), event.getSlot()), 1);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMoveToOtherInventory(InventoryClickEvent event) {
        if (event.isCancelled()) return;
        if (event.getWhoClicked() instanceof Player player) {
            if (event.getAction().equals(InventoryAction.MOVE_TO_OTHER_INVENTORY)) {
                Inventory inventory = event.getClickedInventory();
                assert inventory != null;
                if (List.of(InventoryType.FURNACE, InventoryType.BLAST_FURNACE, InventoryType.SMOKER).contains(event.getInventory().getType()) && !event.getInventory().equals(event.getClickedInventory())) {
                    //this is a furnace, UUIDItems cannot be shift clicked in, but can be shift clicked out
                    return;
                }
                if (inventory.getType().equals(InventoryType.PLAYER)) {
                    trail.processStoreItem(player, event.getInventory(), event.getCurrentItem());
                } else {
                    trail.processRetrieveItem(player, inventory, event.getCurrentItem());
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCloseInventory(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            trail.closed(player);
        }
    }

    /**
     * Prevent UUID items from being duplicated in creative
     *
     * @param event The event
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onItemClone(InventoryClickEvent event) {
        if (event.isCancelled()) return;
        if (event.getWhoClicked() instanceof Player player) {
            if (event.getAction().equals(InventoryAction.CLONE_STACK)) {
                controller.getUUIDItem(event.getCurrentItem()).ifPresent(uuidItem -> {
                    event.setCancelled(true);
                    UtilMessage.message(player, "core.prefix.core", "core.item.uuid.cannot_clone");
                });
            }
        }
    }

    /**
     * Prevent UUID items from being fuel
     *
     * @param event The event
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onItemPutInFuel(InventoryClickEvent event) {
        if (event.getSlotType().equals(InventoryType.SlotType.FUEL)) {
            if (controller.getUUIDItem(event.getCursor()).isPresent()) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player player) {
                    UtilMessage.message(player, "core.prefix.core", "core.item.uuid.cannot_fuel");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryMoveEvent(InventoryMoveItemEvent event) {
        if(event.getDestination().firstEmpty() == -1) {
            return;
        }

        controller.getUUIDItem(event.getItem()).ifPresent(uuidItem -> {
            Location locationSource = event.getSource().getLocation();
            Location locationDestination = event.getDestination().getLocation();
            assert locationSource != null;
            assert locationDestination != null;
            log.info("({}) moved from {} {} to {} {}", uuidItem.getUuid(),
                            event.getSource().getType().toString(), UtilWorld.locationToString(locationSource),
                            event.getDestination().getType().toString(), UtilWorld.locationToString(locationDestination))
                    .setAction("ITEM_INVENTORY_MOVE")
                    .addItemContext(itemFactory.getItemRegistry(), itemFactory.fromItemStack(event.getItem()).orElseThrow())
                    .addContext(LogContext.CURRENT_LOCATION, UtilWorld.locationToString(locationSource))
                    .addContext(LogContext.NEW_LOCATION, UtilWorld.locationToString(locationDestination)).submit();
            itemTrail.step(ItemAction.INVENTORY_MOVE, uuidItem).at(locationSource)
                    .container(event.getSource().getType().name())
                    .detail(UtilWorld.locationToString(locationDestination, true, true)).record();
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryPickupEvent(InventoryPickupItemEvent event) {
        controller.getUUIDItem(event.getItem().getItemStack()).ifPresent(uuidItem -> {
            Location location = event.getInventory().getLocation();
            assert location != null;
            log.info("({}) was picked up by block {} at {}", uuidItem.getUuid(), event.getInventory().getType().name(), UtilWorld.locationToString(location))
                    .setAction("ITEM_INVENTORY_PICKUP")
                    .addItemContext(itemFactory.getItemRegistry(), itemFactory.fromItemStack(event.getItem().getItemStack()).orElseThrow())
                    .addLocationContext(location)
                    .addBlockContext(location.getBlock())
                    .submit();
            itemTrail.step(ItemAction.INVENTORY_PICKUP, uuidItem).at(location)
                    .container(location.getBlock().getType().name()).record();
        });
    }
}
