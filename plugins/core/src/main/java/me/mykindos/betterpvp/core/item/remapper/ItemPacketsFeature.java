package me.mykindos.betterpvp.core.item.remapper;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.model.override.ItemModelOverrideService;

/**
 * Rewrites the items each player is sent: translated names and lore, lore pages and model overrides. Built only where
 * PacketEvents is installed.
 */
@PluginAdapter("packetevents")
public final class ItemPacketsFeature extends BaseFeature {

    @Inject
    ItemPacketsFeature(ItemPacketRemapper remapper, ItemModelOverrideService modelOverrides) {
        listen(remapper, modelOverrides);
    }
}
