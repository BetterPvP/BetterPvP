package me.mykindos.betterpvp.core.menu.listener;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.inventory.window.WindowManager;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The sound of inventory menus opening and closing. Going from one menu to the next is a click, so a button that opens
 * another menu needs no sound of its own.
 */
@Singleton
public class MenuSoundListener implements Listener {

    private final Core plugin;
    private final Set<UUID> inMenu = new HashSet<>();

    @Inject
    MenuSoundListener(Core plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (WindowManager.getInstance().getWindow(event.getInventory()) != null) {
            final boolean first = inMenu.add(event.getPlayer().getUniqueId());
            (first ? SoundEffect.MENU_OPEN : SoundEffect.MENU_CLICK).play(event.getPlayer());
        }
    }

    /** Opening a menu closes the one before it, so only a tick later is it known whether the player left. */
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        final Player player = (Player) event.getPlayer();
        if (!inMenu.contains(player.getUniqueId())) {
            return;
        }
        UtilServer.runTaskLater(plugin, () -> {
            if (WindowManager.getInstance().getOpenWindow(player) == null && inMenu.remove(player.getUniqueId())) {
                SoundEffect.MENU_CLOSE.play(player);
            }
        }, 1L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        inMenu.remove(event.getPlayer().getUniqueId());
    }
}
