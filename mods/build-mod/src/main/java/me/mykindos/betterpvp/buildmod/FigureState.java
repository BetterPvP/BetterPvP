package me.mykindos.betterpvp.buildmod;

import java.util.List;
import lombok.Value;
import lombok.experimental.Accessors;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A model in a menu at one moment, for {@link FigureRenderer}. */
@Value
@Accessors(fluent = true)
class FigureState implements PictureInPictureRenderState {

    /** From a little above. */
    private static final float ABOVE = (float) Math.toRadians(22);
    /** How much of its box it takes. */
    private static final float FILLED = 0.86F;

    List<ModelFigure.Placed> parts;
    Quaternionf turn;
    /** What is in the middle, before it is turned. */
    Vector3f middle;
    int x0;
    int y0;
    int x1;
    int y1;
    /** The pixels of a block. */
    float scale;
    @Nullable ScreenRectangle scissorArea;
    @Nullable ScreenRectangle bounds;

    private static Quaternionf turned(float degrees) {
        return new Quaternionf().rotationX(ABOVE).rotateY((float) Math.toRadians(degrees));
    }

    /**
     * Draws a model as large as fits.
     *
     * @param degrees how far it is turned from where its front shows
     * @param turns   whether it keeps its size while it turns
     */
    static void draw(GuiGraphicsExtractor graphics, ModelFigure figure, double seconds, float degrees, boolean turns, int x0, int y0, int x1, int y1) {
        final ScreenRectangle scissor = graphics.scissorStack.peek();
        final ScreenRectangle bounds = PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor);
        if (figure.isEmpty() || bounds == null || x1 <= x0 || y1 <= y0) {
            return;
        }
        final Quaternionf turn = turned(degrees);
        final Vector3f[] around = figure.around(turns ? new Quaternionf() : turn);
        final Vector3f middle = new Vector3f(around[0]).add(around[1]).div(2);
        final Vector3f size = new Vector3f(around[1]).sub(around[0]);
        if (turns) {
            // The widest and highest it gets on the way around
            final float across = (float) Math.hypot(size.x, size.z);
            size.set(across, size.y * Math.cos(ABOVE) + across * Math.sin(ABOVE), across);
        } else {
            turn.conjugate(new Quaternionf()).transform(middle);
        }
        final float scale = FILLED * Math.min((x1 - x0) / Math.max(size.x, 1 / 16F), (y1 - y0) / Math.max(size.y, 1 / 16F));
        graphics.guiRenderState.addPicturesInPictureState(new FigureState(figure.at(seconds), turn, middle, x0, y0, x1, y1, scale, scissor, bounds));
    }
}
