package me.mykindos.betterpvp.clans.display;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.sidebar.Sidebar;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarType;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The clan sidebar and HUD, and clan names and colours above players.
 */
public final class ClanDisplayFeature implements Feature {

    private final List<Listener> listeners;
    private final Clans clans;
    private final ClansSidebarListener sidebarListener;
    private final SidebarController sidebarController;
    private final ClanHudInfo hudInfo;

    @Inject
    ClanDisplayFeature(Clans clans, ClansSidebarListener sidebarListener, PlayerName playerName,
                       SidebarController sidebarController, ClanHudInfo hudInfo) {
        this.listeners = List.of(sidebarListener, playerName);
        this.clans = clans;
        this.sidebarListener = sidebarListener;
        this.sidebarController = sidebarController;
        this.hudInfo = hudInfo;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public void enable() {
        if (sidebarListener.isEnabled()) {
            sidebarController.setDefaultProvider(gamer -> new Sidebar(gamer,
                    clans.getConfig().getString("server.sidebar.title"), SidebarType.GENERAL));
            sidebarController.setHudProvider(hudInfo::render);
        }
    }

}
