package me.mykindos.betterpvp.core.framework;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.hat.HatProtocol;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;

/**
 * Packet hats, which show a player's hat item to others, and the per-player sidebar and HUD. PacketEvents is a
 * required dependency of core, so the gate only says what the hats need.
 */
@PluginAdapter("PacketEvents")
public final class HatsAndSidebarsFeature extends BaseFeature {

    private final PacketHatController controller;

    @Inject
    HatsAndSidebarsFeature(HatProtocol hats, SidebarController sidebars, PacketHatController controller) {
        listen(hats, sidebars);
        this.controller = controller;
    }

    @Override
    public void enable() {
        controller.start();
    }

    @Override
    public void disable() {
        controller.stop();
    }
}
