package me.mykindos.betterpvp.core.framework.display.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.FloatArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.framework.display.DisplayEditorManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;

/**
 * {@code /display transform translate <set|add> <x> <y> <z>} sets or adds to the selected display's translation.
 */
@Singleton
@BrigadierSubCommand(DisplayTransformSubCommand.class)
public class DisplayTranslateSubCommand extends BrigadierCommand {

    private final CommandArgument<Float> x = CommandArgument.of("x", FloatArgumentType::floatArg);
    private final CommandArgument<Float> y = CommandArgument.of("y", FloatArgumentType::floatArg);
    private final CommandArgument<Float> z = CommandArgument.of("z", FloatArgumentType::floatArg);

    private final DisplayEditorManager displayEditorManager;

    @Inject
    public DisplayTranslateSubCommand(ClientManager clientManager, DisplayEditorManager displayEditorManager) {
        super(clientManager, "translate", "core.command.display-translate.description");
        this.displayEditorManager = displayEditorManager;
        playerOnly(input -> apply(input, true), literal("set"), x, y, z);
        playerOnly(input -> apply(input, false), literal("add"), x, y, z);
    }

    private void apply(PlayerInput input, boolean set) {
        final Player player = input.player();
        final Display selectedDisplay = displayEditorManager.getSelectedDisplay(player);
        if (selectedDisplay == null) {
            UtilMessage.message(player, "core.prefix.display", "core.display.not_selecting");
            return;
        }
        final float x = input.get(this.x);
        final float y = input.get(this.y);
        final float z = input.get(this.z);
        final Transformation transformation = selectedDisplay.getTransformation();
        final Vector3f vector = transformation.getTranslation();
        if (set) {
            vector.set(x, y, z);
        } else {
            vector.add(x, y, z);
        }
        selectedDisplay.setTransformation(transformation);
        UtilMessage.message(player, "core.prefix.display", "core.display.translate.success");
    }
}
