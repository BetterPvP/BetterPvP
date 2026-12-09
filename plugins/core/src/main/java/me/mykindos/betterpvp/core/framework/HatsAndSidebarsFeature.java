package me.mykindos.betterpvp.core.framework;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.hat.HatProtocol;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Packet hats, which show a player's hat item to others, and the per-player sidebar and HUD. PacketEvents is a
 * required dependency of core, so the gate only says what the hats need.
 */
@PluginAdapter("PacketEvents")
public final class HatsAndSidebarsFeature implements Feature {

    private final List<Listener> listeners;
    private final PacketHatController controller;

    @Inject
    HatsAndSidebarsFeature(HatProtocol hats, SidebarController sidebars, PacketHatController controller) {
        this.listeners = List.of(hats, sidebars);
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

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
