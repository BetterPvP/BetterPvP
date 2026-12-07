package me.mykindos.betterpvp.core.item.component.impl.uuid;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.events.items.SpecialItemLootEvent;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.PendingLog;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Objects;
import java.util.Optional;

/** Follows unique items lying in the world: looted, dropped, picked up, despawned, dispensed or blown out of a chest. */
@Singleton
@CustomLog
public class UuidWorldListener implements Listener {

    private final ItemFactory itemFactory;
    private final UUIDController controller;
    private final ItemTrail itemTrail;

    @Inject
    UuidWorldListener(ItemFactory itemFactory, UUIDController controller, ItemTrail itemTrail) {
        this.itemFactory = itemFactory;
        this.controller = controller;
        this.itemTrail = itemTrail;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUUIDDrop(SpecialItemLootEvent event) {
        controller.getUUIDItem(event.getItemInstance().getItemStack()).ifPresent(uuidItem -> {
            Location location = event.getLocation();
            log.info("({}) was looted from {} at {}",
                    uuidItem.getUuid(), event.getSource().getId(), UtilWorld.locationToString(location))
                    .setAction("ITEM_LOOT_SPAWN")
                    .addItemContext(itemFactory.getItemRegistry(), event.getItemInstance())
                    .addContext(LogContext.SOURCE, event.getSource().getId())
                    .addLocationContext(location).submit();
            itemTrail.step(ItemAction.LOOT_SPAWN, uuidItem).at(location).detail(event.getSource().getId()).record();
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUUIDPickup(EntityPickupItemEvent event) {
        if (event.isCancelled()) return;
        Optional<UUIDItem> uuidItemOptional = controller.getUUIDItem(event.getItem().getItemStack());
        if (uuidItemOptional.isEmpty()) {
            return;
        }
        UUIDItem uuidItem = uuidItemOptional.get();
        Location location = event.getEntity().getLocation();
        PendingLog pendingLog = log.info("{} picked up ({}) at {}",
                event.getEntity().getName(), uuidItem.getUuid(), UtilWorld.locationToString(location))
                .setAction("ITEM_PICKUP").addLocationContext(location);

        if (event.getEntity() instanceof Player player) {
            pendingLog.addClientContext(player);
        }

        final ItemInstance instance = itemFactory.fromItemStack(event.getItem().getItemStack()).orElseThrow();
        pendingLog.addItemContext(itemFactory.getItemRegistry(), instance).submit();
        itemTrail.step(ItemAction.PICKUP, uuidItem).by(event.getEntity()).at(location).record();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUUIDDrop(PlayerDropItemEvent event) {
        if (event.isCancelled()) return;

        Optional<UUIDItem> uuidItemOptional = controller.getUUIDItem(event.getItemDrop().getItemStack());
        if (uuidItemOptional.isEmpty()) {
            return;
        }
        UUIDItem uuidItem = uuidItemOptional.get();
        Location location = event.getPlayer().getLocation();
        log.info("{} dropped ({}) at ({})", event.getPlayer().getName(), uuidItem.getUuid(), UtilWorld.locationToString(location))
                .setAction("ITEM_DROP")
                .addClientContext(event.getPlayer())
                .addLocationContext(location)
                .addItemContext(itemFactory.getItemRegistry(), itemFactory.fromItemStack(event.getItemDrop().getItemStack()).orElseThrow())
                .submit();
        itemTrail.step(ItemAction.DROP, uuidItem).by(event.getPlayer()).at(location).record();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onItemDespawn(ItemDespawnEvent event) {
        controller.getUUIDItem(event.getEntity().getItemStack()).ifPresent(uuidItem -> {
            Location location = event.getEntity().getLocation();
            log.info("{} despawned at ({})", uuidItem.getUuid(), UtilWorld.locationToString(location))
                    .setAction("ITEM_DESPAWN")
                    .addItemContext(itemFactory.getItemRegistry(), itemFactory.fromItemStack(event.getEntity().getItemStack()).orElseThrow())
                    .addLocationContext(location)
                    .submit();
            itemTrail.step(ItemAction.DESPAWN, uuidItem).at(location).record();
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockDropItemEvent(BlockDropItemEvent event) {
        if (event.isCancelled()) return;
        event.getItems().forEach(item -> {
            controller.getUUIDItem(item.getItemStack()).ifPresent(uuidItem -> {
                Location location = event.getBlock().getLocation();
                log.info("{} caused ({}) to be dropped from block {} at {}", event.getPlayer().getName(),
                                uuidItem.getUuid(), event.getBlockState().getType().name(), UtilWorld.locationToString(location))
                        .setAction("ITEM_CONTAINER_BREAK")
                        .addItemContext(itemFactory.getItemRegistry(), itemFactory.fromItemStack(item.getItemStack()).orElseThrow())
                        .addLocationContext(location)
                        .addBlockContext(event.getBlockState())
                        .addClientContext(event.getPlayer()).submit();
                itemTrail.step(ItemAction.CONTAINER_BREAK, uuidItem).by(event.getPlayer()).at(location)
                        .container(event.getBlockState().getType().name()).record();
            });
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockDispenseEvent(BlockDispenseEvent event) {
        controller.getUUIDItem(event.getItem()).ifPresent(uuidItem -> {
            Location location = event.getBlock().getLocation();
            log.info("({}) was dispensed from block {} at {}", uuidItem.getUuid(), event.getBlock().getType().name(),
                            UtilWorld.locationToString(location)).setAction("ITEM_BLOCK_DISPENSE")
                    .addItemContext(itemFactory.getItemRegistry(), itemFactory.fromItemStack(event.getItem()).orElseThrow())
                    .addLocationContext(location)
                    .addBlockContext(event.getBlock())
                    .submit();
            itemTrail.step(ItemAction.BLOCK_DISPENSE, uuidItem).at(location)
                    .container(event.getBlock().getType().name()).record();
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().forEach(block -> {
            if (block.getState() instanceof Container container) {
                container.getInventory().forEach(itemStack -> {
                    controller.getUUIDItem(itemStack).ifPresent(uuidItem -> {
                        Location location = container.getLocation();
                        log.info("({}) was dropped due to explosion from {} at {}", uuidItem.getUuid(), container.getType().name(),
                                        UtilWorld.locationToString(location)).setAction("ITEM_CONTAINER_EXPLODE")
                                .addItemContext(itemFactory.getItemRegistry(), itemFactory.fromItemStack(itemStack).orElseThrow())
                                .addLocationContext(location)
                                .addBlockContext(block)
                                .submit();
                        itemTrail.step(ItemAction.CONTAINER_EXPLODE, uuidItem).at(location)
                                .container(block.getType().name()).record();
                    });
                });
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMusicDiskPlay(PlayerInteractEvent event) {
        if (event.getAction().equals(Action.RIGHT_CLICK_BLOCK)) {
            if (Objects.requireNonNull(event.getClickedBlock()).getType().equals(Material.JUKEBOX)) {
                if (controller.getUUIDItem(event.getItem()).isPresent()) {
                    //prevent using an UUIDItem in a Jukebox
                    event.setCancelled(true);
                }
            }
        }
    }
}
