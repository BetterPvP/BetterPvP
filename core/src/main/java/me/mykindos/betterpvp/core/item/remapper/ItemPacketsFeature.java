package me.mykindos.betterpvp.core.item.remapper;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.item.model.override.ItemModelOverrideService;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Rewrites the items each player is sent: translated names and lore, lore pages and model overrides. Built only where
 * PacketEvents is installed.
 */
@PluginAdapter("packetevents")
public final class ItemPacketsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ItemPacketsFeature(ItemPacketRemapper remapper, ItemModelOverrideService modelOverrides) {
        this.listeners = List.of(remapper, modelOverrides);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
