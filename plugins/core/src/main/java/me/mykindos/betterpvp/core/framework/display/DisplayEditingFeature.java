package me.mykindos.betterpvp.core.framework.display;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.display.command.DisplayCommand;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Picking display entities in the world and moving, turning and scaling them with /display.
 */
public final class DisplayEditingFeature extends BaseFeature {

    @Inject
    DisplayEditingFeature(DisplayEditorManager displayEditorManager, DisplayCommand displayCommand) {
        listen(displayEditorManager);
        command(displayCommand);
    }
}
