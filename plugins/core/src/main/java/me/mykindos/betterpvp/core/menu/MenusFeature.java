package me.mykindos.betterpvp.core.menu;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.menu.dialog.DialogSessions;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.listener.MenuListener;
import me.mykindos.betterpvp.core.menu.listener.MenuSoundListener;

/**
 * Clicks and drags in the inventory menus players have open and the sounds of those menus, keeping player inventory menus in step as players join
 * and leave, and the dialog screens and sessions behind the dialog menus.
 */
public final class MenusFeature extends BaseFeature {

    @Inject
    MenusFeature(DialogSessions dialogSessions, GuiScreens guiScreens, MenuListener menuListener,
                 MenuSoundListener menuSounds) {
        listen(dialogSessions, guiScreens, menuListener, menuSounds);
    }
}
