package me.mykindos.betterpvp.core.framework.metrics;

import com.sun.management.HotSpotDiagnosticMXBean;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerLoadEvent;

import java.lang.management.ManagementFactory;

/**
 * Has Java keep little free heap while nobody is online, so a collection gives the rest back to the machine. With players
 * on, a small heap costs more processor time in collections than the memory is worth, so the first one to join brings the
 * usual share back.
 */
@Singleton
public class EmptyServerHeap implements Listener {

    private static final String MIN_FREE = "MinHeapFreeRatio";
    private static final String MAX_FREE = "MaxHeapFreeRatio";

    private final HotSpotDiagnosticMXBean java = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
    private final String usualMinFree = java.getVMOption(MIN_FREE).getValue();
    private final String usualMaxFree = java.getVMOption(MAX_FREE).getValue();

    @Inject
    EmptyServerHeap() {
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerLoad(ServerLoadEvent event) {
        if (Bukkit.getOnlinePlayers().isEmpty()) {
            shrink();
        }
    }

    // Java refuses a minimum above the maximum, so the maximum goes up before the minimum and comes down after it
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        java.setVMOption(MAX_FREE, usualMaxFree);
        java.setVMOption(MIN_FREE, usualMinFree);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        // The player who quits is still counted
        if (Bukkit.getOnlinePlayers().size() <= 1) {
            shrink();
        }
    }

    private void shrink() {
        java.setVMOption(MIN_FREE, "10");
        java.setVMOption(MAX_FREE, "25");
    }
}
