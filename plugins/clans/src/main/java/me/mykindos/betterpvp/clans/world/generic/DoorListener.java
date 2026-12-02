package me.mykindos.betterpvp.clans.world.generic;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import org.bukkit.Effect;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Openable;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

@Singleton
public class DoorListener implements Listener {

    private final ClanManager clanManager;
    private final CooldownManager cooldownManager;

    @Inject
    DoorListener(ClanManager clanManager, CooldownManager cooldownManager) {
        this.clanManager = clanManager;
        this.cooldownManager = cooldownManager;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.OFF_HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null) return;

        // Different to DoorAccess cooldown
        if(!cooldownManager.use(event.getPlayer(), "DoorOpen", 0.05, false)) return;

        if (block.getType() == Material.IRON_DOOR || block.getType() == Material.IRON_TRAPDOOR) {

            if (!clanManager.hasAccess(event.getPlayer(), block.getLocation())) {
                if (cooldownManager.use(event.getPlayer(), "Door", 2.5, false)) {
                    block.getWorld().playEffect(block.getLocation(), Effect.ZOMBIE_CHEW_WOODEN_DOOR, 0);
                }

                event.setCancelled(true);
                return;
            }


            BlockData doorData = block.getBlockData();
            Openable door = (Openable) doorData;

            if (door.isOpen()) {
                door.setOpen(false);
                block.getWorld().playSound(block.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 1f, 1f);
            } else {
                door.setOpen(true);
                block.getWorld().playSound(block.getLocation(), Sound.BLOCK_IRON_DOOR_OPEN, 1f, 1f);
            }

            block.setBlockData(doorData);
            block.getState().update();

            var ep = ((CraftPlayer) event.getPlayer()).getHandle();
            ClientboundAnimatePacket packet = new ClientboundAnimatePacket(ep, 0);
            ep.connection.send(packet);
            event.setCancelled(true);
        }

    }
}
