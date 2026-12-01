package me.mykindos.betterpvp.core.framework.display.command;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.display.DisplayEditorManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;

import java.util.List;

@Singleton
public class DisplayTransformSubCommand extends Command {

    private final DisplayEditorManager displayEditorManager;

    @Inject
    DisplayTransformSubCommand(DisplayEditorManager displayEditorManager, DisplayTranslateSubCommand translate,
                               DisplayRotateSubCommand rotate, DisplayScaleSubCommand scale) {
        this.displayEditorManager = displayEditorManager;
        subCommands.addAll(List.of(translate, rotate, scale));
    }

    @Override
    public String getName() {
        return "transform";
    }

    @Override
    public String getDescription() {
        return "core.command.display-transform.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        UtilMessage.message(player, "core.prefix.display", "core.display.transform.usage");
    }
}
