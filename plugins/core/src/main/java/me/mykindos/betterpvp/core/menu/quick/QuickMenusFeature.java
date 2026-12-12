package me.mykindos.betterpvp.core.menu.quick;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Quick menus, read from window clicks as they arrive as packets. The packet listener registers itself with
 * PacketEvents when it's built, so building this feature is what turns quick menus on.
 */
@PluginAdapter("packetevents")
public final class QuickMenusFeature extends BaseFeature {

    @Inject
    QuickMenusFeature(QuickMenuPacketListener packets) {
        // Built for its registration with PacketEvents, which it does in its constructor
    }
}
