package me.mykindos.betterpvp.core.framework.display.command;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.display.DisplayEditorManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;

@Singleton
public class DisplayDeselectSubCommand extends Command {

    private final DisplayEditorManager displayEditorManager;

    @Inject
    DisplayDeselectSubCommand(DisplayEditorManager displayEditorManager) {
        this.displayEditorManager = displayEditorManager;
    }

    @Override
    public String getName() {
        return "deselect";
    }

    @Override
    public String getDescription() {
        return "core.command.display-deselect.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        final boolean deselected = displayEditorManager.selectDisplay(player, null);
        if (!deselected) {
            UtilMessage.message(player, "core.prefix.display", "core.display.not_selecting");
            return;
        }
        UtilMessage.message(player, "core.prefix.display", "core.display.deselected");
    }

}
