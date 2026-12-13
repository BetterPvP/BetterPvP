package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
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

    /**
     * Reloaded with the plugin. Each one is also reloaded once when the feature enables, so it starts with its
     * settings read.
     */
    default Collection<Reloadable> reloadables() {
        return List.of();
    }

    /**
     * Items, leaderboards, tips and achievements this feature adds. They are registered for every feature before
     * any feature's listeners or {@link #enable()} run.
     */
    default FeatureContent content() {
        return FeatureContent.NONE;
    }

    default void enable() {
    }

    default void disable() {
    }

}
