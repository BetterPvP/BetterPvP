package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.command.Command;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * One piece of a plugin that is switched on or off as a unit. Its constructor lists everything it registers,
 * so the class reads as the feature's manifest.
 * <p>
 * The class is the key in the plugin's feature map. {@code @RunsOn} and {@code @PluginAdapter} on it decide
 * whether the feature is built on this server at all.
 */
public interface Feature {

    default Collection<Listener> listeners() {
        return List.of();
    }

    default Collection<Command> commands() {
        return List.of();
    }

    /**
     * Objects with {@code @UpdateEvent} methods that are not listeners.
     */
    default Collection<Object> tickers() {
        return List.of();
    }

    default void enable() {
    }

    default void disable() {
    }

}
