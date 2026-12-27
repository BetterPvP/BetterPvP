package me.mykindos.betterpvp.core.framework.display.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.framework.display.DisplayEditorManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

/**
 * {@code /display interpolation <delay|duration> <ticks>} sets the selected display's interpolation delay or duration.
 */
@Singleton
@BrigadierSubCommand(DisplayCommand.class)
public class DisplayInterpolationSubCommand extends BrigadierCommand {

    private final CommandArgument<Integer> ticks = CommandArgument.of("ticks", IntegerArgumentType::integer);

    private final DisplayEditorManager displayEditorManager;

    @Inject
    public DisplayInterpolationSubCommand(ClientManager clientManager, DisplayEditorManager displayEditorManager) {
        super(clientManager, "interpolation", "core.command.display-interpolation.description");
        this.displayEditorManager = displayEditorManager;
        playerOnly(input -> interpolate(input, true), literal("delay"), ticks);
        playerOnly(input -> interpolate(input, false), literal("duration"), ticks);
    }

    private void interpolate(PlayerInput input, boolean delay) {
        final Player player = input.player();
        final Display selectedDisplay = displayEditorManager.getSelectedDisplay(player);
        if (selectedDisplay == null) {
            UtilMessage.message(player, "core.prefix.display", "core.display.not_selecting");
            return;
        }
        final int ticks = input.get(this.ticks);
        if (delay) {
            selectedDisplay.setInterpolationDelay(ticks);
        } else {
            selectedDisplay.setInterpolationDuration(ticks);
        }
        UtilMessage.message(player, "core.prefix.display", "core.display.interpolation.set", Component.text(delay ? "delay" : "duration"), Component.text(ticks));
    }
}
