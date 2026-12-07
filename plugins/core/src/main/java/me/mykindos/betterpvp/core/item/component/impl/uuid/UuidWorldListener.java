package me.mykindos.betterpvp.core.item.component.impl.uuid;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.events.items.SpecialItemLootEvent;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Container;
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

    private final UUIDController controller;
    private final ItemTrail itemTrail;

    @Inject
    UuidWorldListener(UUIDController controller, ItemTrail itemTrail) {
        this.controller = controller;
        this.itemTrail = itemTrail;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUUIDDrop(SpecialItemLootEvent event) {
        controller.getUUIDItem(event.getItemInstance().getItemStack()).ifPresent(uuidItem -> {
            Location location = event.getLocation();
            log.info("({}) was looted from {} at {}",
                    uuidItem.getUuid(), event.getSource().getId(), UtilWorld.locationToString(location)).submit();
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
        log.info("{} picked up ({}) at {}",
                event.getEntity().getName(), uuidItem.getUuid(), UtilWorld.locationToString(location)).submit();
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
                .submit();
        itemTrail.step(ItemAction.DROP, uuidItem).by(event.getPlayer()).at(location).record();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onItemDespawn(ItemDespawnEvent event) {
        controller.getUUIDItem(event.getEntity().getItemStack()).ifPresent(uuidItem -> {
            Location location = event.getEntity().getLocation();
            log.info("{} despawned at ({})", uuidItem.getUuid(), UtilWorld.locationToString(location)).submit();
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
                        .submit();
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
                            UtilWorld.locationToString(location)).submit();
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
                                        UtilWorld.locationToString(location)).submit();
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
