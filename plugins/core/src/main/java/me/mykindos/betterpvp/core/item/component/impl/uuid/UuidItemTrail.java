package me.mykindos.betterpvp.core.item.component.impl.uuid;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

/**
 * Where each unique item a player carries goes when it leaves their hands: stored in a container, taken out of one,
 * or carried off when they log out. It remembers the item a player picked up and the inventory it came from until
 * the item is put down, because closing an inventory with an item on the cursor fires nothing else.
 */
@Singleton
@CustomLog
class UuidItemTrail {

    /**
     * A list of inventories that do not store items. I.e. a crafting table or anvil
     */
    private static final List<InventoryType> INVENTORY_NO_STORE_TYPES = List.of(
            InventoryType.ANVIL,
            InventoryType.WORKBENCH,
            InventoryType.CRAFTING
    );

    private final UUIDController controller;
    private final ItemFactory itemFactory;
    private final ItemTrail itemTrail;
    private final Map<Player, Inventory> lastInventory = new WeakHashMap<>();
    private final Map<Player, UUIDController.UUIDEntry> lastHeldUUIDItem = new WeakHashMap<>();

    @Inject
    UuidItemTrail(UUIDController controller, ItemFactory itemFactory, ItemTrail itemTrail) {
        this.controller = controller;
        this.itemFactory = itemFactory;
        this.itemTrail = itemTrail;
    }

    /** Remembers the unique item a player just picked up with the cursor, and the inventory it came from. */
    void pickedUp(Player player, Inventory from, ItemStack itemStack) {
        controller.getUUIDItem(itemStack).ifPresent(item -> {
            lastInventory.put(player, from);
            lastHeldUUIDItem.put(player, new UUIDController.UUIDEntry(item,
                    itemFactory.fromItemStack(Objects.requireNonNull(itemStack)).orElseThrow()));
        });
    }

    /** Logs a closed inventory as the place a still-carried unique item was taken from. */
    void closed(Player player) {
        if (lastHeldUUIDItem.containsKey(player) && lastInventory.containsKey(player)) {
            //the player is holding an item, and the inventory has closed. This means they have the item.
            UUIDController.UUIDEntry entry = lastHeldUUIDItem.get(player);
            UUIDItem item = entry.getUuidItem();
            ItemInstance instance = entry.getInstance();

            Inventory inventory = lastInventory.get(player);
            if (inventory.getType().equals(InventoryType.PLAYER)) {
                //The last inventory is player, so not actually retrieving
                lastHeldUUIDItem.remove(player);
                lastInventory.remove(player);
                return;
            }
            Location location = inventory.getLocation();
            assert location != null;
            log.info("{} retrieved ({}) from {} at {}", player.getName(), item.getUuid(),
                            Objects.requireNonNull(inventory).getType().name(), UtilWorld.locationToString(location))
                    .setAction("ITEM_RETRIEVE")
                    .addClientContext(player)
                    .addLocationContext(location)
                    .addItemContext(itemFactory.getItemRegistry(), instance)
                    .addBlockContext(location.getBlock())
                    .submit();
            itemTrail.step(ItemAction.RETRIEVE, item).by(player).at(location)
                    .container(location.getBlock().getType().name()).record();

            lastHeldUUIDItem.remove(player);
            lastInventory.remove(player);
        }
    }

    void processExit(Player player) {
        if (lastHeldUUIDItem.containsKey(player) && lastInventory.containsKey(player)) {
            //the player is holding an item, and the inventory has closed. This means they have the item.
            UUIDController.UUIDEntry entry = lastHeldUUIDItem.get(player);
            UUIDItem item = entry.getUuidItem();
            ItemInstance instance = entry.getInstance();

            Inventory inventory = lastInventory.get(player);
            if (inventory.getType().equals(InventoryType.PLAYER)) {
                //The last inventory is player, so not actually retrieving
                lastHeldUUIDItem.remove(player);
                lastInventory.remove(player);
                return;
            }
            Location location = inventory.getLocation();
            assert location != null;
            log.info("({}) dropped due to disconnect ({}) from {} at ({})", player.getName(), item.getUuid(),
                            Objects.requireNonNull(inventory).getType().name(), UtilWorld.locationToString(location))
                    .setAction("ITEM_DROP")
                    .addClientContext(player)
                    .addItemContext(itemFactory.getItemRegistry(), instance)
                    .addLocationContext(location)
                    .submit();
            itemTrail.step(ItemAction.DROP, item).by(player).at(location).record();

            lastHeldUUIDItem.remove(player);
            lastInventory.remove(player);
        }
        Location location = player.getLocation();
        controller.getUUIDItems(player).forEach(entry -> {
            log.info("{} Logged out with ({}) at ({})", player.getName(), entry.getUuidItem().getUuid(),
                            UtilWorld.locationToString(location))
                    .setAction("ITEM_LOGOUT")
                    .addClientContext(player)
                    .addItemContext(itemFactory.getItemRegistry(), entry.getInstance())
                    .addLocationContext(location)
                    .submit();
            itemTrail.step(ItemAction.LOGOUT, entry.getUuidItem()).by(player).at(location).record();
        });
    }

    void placeItemLogic(Player player, Inventory inventory, ItemStack itemStack) {
        if (!INVENTORY_NO_STORE_TYPES.contains(inventory.getType())) {
            //This is an inventory that can store items
            if (lastInventory.containsKey(player)) {
                if (lastInventory.get(player) != inventory) {
                    if (inventory.getType().equals(InventoryType.PLAYER)) {
                        processRetrieveItem(player, lastInventory.get(player), itemStack);
                    } else {
                        processStoreItem(player, inventory, itemStack);
                    }
                }
            }
            lastInventory.remove(player);
            lastHeldUUIDItem.remove(player);
        }

    }

    void processRetrieveItem(Player player, Inventory inventory, ItemStack itemStack) {
        if (!INVENTORY_NO_STORE_TYPES.contains(inventory.getType())) {
            //this inventory can store items, therefore we can retrieve from it
            controller.getUUIDItem(itemStack).ifPresent(item -> {
                Location location = inventory.getLocation();
                assert location != null;
                log.info("{} retrieved ({}) from {} at ({})", player.getName(), item.getUuid(),
                                Objects.requireNonNull(inventory).getType().name(), UtilWorld.locationToString(location))
                        .setAction("ITEM_RETRIEVE")
                        .addClientContext(player)
                        .addLocationContext(location)
                        .addItemContext(itemFactory.getItemRegistry(), itemFactory.fromItemStack(itemStack).orElseThrow())
                        .addBlockContext(location.getBlock()).submit();
                itemTrail.step(ItemAction.RETRIEVE, item).by(player).at(location)
                        .container(location.getBlock().getType().name()).record();
            });

        }
    }

    void processStoreItem(Player player, Inventory inventory, ItemStack itemStack) {
        if (!INVENTORY_NO_STORE_TYPES.contains(inventory.getType())) {
            //this inventory can store items
            controller.getUUIDItem(itemStack).ifPresent(item -> {
                Location location = inventory.getLocation();
                assert location != null;
                log.info("{} stored ({}) in {} at ({})", player.getName(), item.getUuid(), inventory.getType().name(), UtilWorld.locationToString(location))
                        .setAction("ITEM_CONTAINER_STORE")
                        .addClientContext(player)
                        .addItemContext(itemFactory.getItemRegistry(), itemFactory.fromItemStack(itemStack).orElseThrow())
                        .addBlockContext(location.getBlock())
                        .addLocationContext(location).submit();
                itemTrail.step(ItemAction.CONTAINER_STORE, item).by(player).at(location)
                        .container(location.getBlock().getType().name()).record();
            });
        }
    }

    void processStoreItemInSlot(Player player, Inventory inventory, int slot) {
        processStoreItem(player, inventory, inventory.getItem(slot));
    }
}
