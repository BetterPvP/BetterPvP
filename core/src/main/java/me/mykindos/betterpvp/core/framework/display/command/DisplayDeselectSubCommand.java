package me.mykindos.betterpvp.core.framework.display.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.framework.display.DisplayEditorManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;

/**
 * {@code /display deselect} drops the display the executor is editing.
 */
@Singleton
@BrigadierSubCommand(DisplayCommand.class)
public class DisplayDeselectSubCommand extends BrigadierCommand {

    private final DisplayEditorManager displayEditorManager;

    @Inject
    public DisplayDeselectSubCommand(ClientManager clientManager, DisplayEditorManager displayEditorManager) {
        super(clientManager, "deselect", "core.command.display-deselect.description");
        this.displayEditorManager = displayEditorManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        if (!displayEditorManager.selectDisplay(player, null)) {
            UtilMessage.message(player, "core.prefix.display", "core.display.not_selecting");
            return;
        }
        UtilMessage.message(player, "core.prefix.display", "core.display.deselected");
    }
}
