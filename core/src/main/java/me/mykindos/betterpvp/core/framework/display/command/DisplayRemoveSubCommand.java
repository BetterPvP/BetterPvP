package me.mykindos.betterpvp.core.framework.display.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.framework.display.DisplayEditorManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

/**
 * {@code /display remove} removes the display the executor is editing.
 */
@Singleton
@BrigadierSubCommand(DisplayCommand.class)
public class DisplayRemoveSubCommand extends BrigadierCommand {

    private final DisplayEditorManager displayEditorManager;

    @Inject
    public DisplayRemoveSubCommand(ClientManager clientManager, DisplayEditorManager displayEditorManager) {
        super(clientManager, "remove", "core.command.display-remove.description");
        this.displayEditorManager = displayEditorManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Display selectedDisplay = displayEditorManager.getSelectedDisplay(player);
        if (!displayEditorManager.selectDisplay(player, null)) {
            UtilMessage.message(player, "core.prefix.display", "core.display.not_selecting");
            return;
        }
        selectedDisplay.remove();
        UtilMessage.message(player, "core.prefix.display", "core.display.despawned");
    }
}
