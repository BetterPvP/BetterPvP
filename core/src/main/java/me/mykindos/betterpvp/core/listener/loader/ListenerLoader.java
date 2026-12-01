package me.mykindos.betterpvp.core.listener.loader;

import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import org.bukkit.Bukkit;
import org.bukkit.event.Listener;

/**
 * Registers the listeners a plugin's features built with Bukkit and the plugin's own listener list.
 */
public final class ListenerLoader {

    private ListenerLoader() {
    }

    /** Registers {@code listener} unless the plugin already has it, and says whether it did. */
    public static boolean register(BPvPPlugin plugin, Listener listener) {
        if (!plugin.getListeners().contains(listener)) {
            plugin.getListeners().add(listener);
            Bukkit.getPluginManager().registerEvents(listener, plugin);
            return true;
        }
        return false;
    }
}
