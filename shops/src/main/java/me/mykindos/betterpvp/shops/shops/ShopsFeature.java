package me.mykindos.betterpvp.shops.shops;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.shops.commands.ShopsCommand;
import me.mykindos.betterpvp.shops.shops.listeners.ShopListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Buying and selling at shops, dynamic prices and the {@code /shops} admin command.
 */
public final class ShopsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    ShopsFeature(ShopListener shopListener, ShopsCommand shopsCommand) {
        this.listeners = List.of(shopListener);
        this.commands = List.of(shopsCommand);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

}
