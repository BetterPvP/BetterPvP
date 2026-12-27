package me.mykindos.betterpvp.core.framework.display.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.FloatArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandLiteral;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.framework.display.DisplayEditorManager;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * {@code /display transform rotate <left|right> <set|add> <degrees> <x> <y> <z> [pivot]} turns the selected display about an axis, optionally around its centre.
 */
@Singleton
@BrigadierSubCommand(DisplayTransformSubCommand.class)
public class DisplayRotateSubCommand extends BrigadierCommand {

    private final CommandArgument<Float> degrees = CommandArgument.of("degrees", FloatArgumentType::floatArg);
    private final CommandArgument<Float> x = CommandArgument.of("x", FloatArgumentType::floatArg);
    private final CommandArgument<Float> y = CommandArgument.of("y", FloatArgumentType::floatArg);
    private final CommandArgument<Float> z = CommandArgument.of("z", FloatArgumentType::floatArg);

    private final DisplayEditorManager displayEditorManager;

    @Inject
    public DisplayRotateSubCommand(ClientManager clientManager, DisplayEditorManager displayEditorManager) {
        super(clientManager, "rotate", "core.command.display-rotate.description");
        this.displayEditorManager = displayEditorManager;
        rotation(literal("left"), false);
        rotation(literal("right"), true);
    }

    private void rotation(CommandLiteral side, boolean right) {
        playerOnly(input -> rotate(input, right, true, false), side, literal("set"), degrees, x, y, z);
        playerOnly(input -> rotate(input, right, true, true), side, literal("set"), degrees, x, y, z, literal("pivot"));
        playerOnly(input -> rotate(input, right, false, false), side, literal("add"), degrees, x, y, z);
        playerOnly(input -> rotate(input, right, false, true), side, literal("add"), degrees, x, y, z, literal("pivot"));
    }

    private void rotate(PlayerInput input, boolean right, boolean set, boolean pivot) {
        final Player player = input.player();
        final Display selectedDisplay = displayEditorManager.getSelectedDisplay(player);
        if (selectedDisplay == null) {
            UtilMessage.message(player, "core.prefix.display", "core.display.not_selecting");
            return;
        }
        final float degrees = input.get(this.degrees);
        float x = input.get(this.x);
        float y = input.get(this.y);
        float z = input.get(this.z);
        final Transformation transformation = selectedDisplay.getTransformation();
        final Quaternionf rotation = right ? transformation.getRightRotation() : transformation.getLeftRotation();
        if (pivot) {
            x += transformation.getTranslation().x + transformation.getScale().x / 2;
            y += transformation.getTranslation().y;
            z += transformation.getTranslation().z + transformation.getScale().z / 2;
        }
        if (set) {
            rotation.setAngleAxis(Math.toRadians(degrees), x, y, z);
            UtilMath.rotateAround(transformation, transformation.getLeftRotation(), transformation.getRightRotation(), new Vector3f(x, y, z));
        } else {
            rotation.rotateAxis((float) Math.toRadians(degrees), x, y, z);
        }
        selectedDisplay.setTransformation(transformation);
        UtilMessage.message(player, "core.prefix.display", "core.display.rotate.success");
    }
}
