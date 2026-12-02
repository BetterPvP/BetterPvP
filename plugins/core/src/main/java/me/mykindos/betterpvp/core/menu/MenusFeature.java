package me.mykindos.betterpvp.core.menu;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.menu.dialog.DialogSessions;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.listener.MenuListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Clicks and drags in the inventory menus players have open, keeping player inventory menus in step as players join
 * and leave, and the dialog screens and sessions behind the dialog menus.
 */
public final class MenusFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    MenusFeature(DialogSessions dialogSessions, GuiScreens guiScreens, MenuListener menuListener) {
        this.listeners = List.of(dialogSessions, guiScreens, menuListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
