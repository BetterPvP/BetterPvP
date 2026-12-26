package me.mykindos.betterpvp.buildmod;

import java.util.Comparator;
import java.util.List;
import lombok.Value;
import lombok.experimental.UtilityClass;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Boxes, arrows and names in the world that stand out on any ground. */
@UtilityClass
class WorldMarks {

    /** Set while a picture of the build is taken. */
    boolean hidden;
    private static final float LINE = 3;
    /** The dark edge that a line keeps on both sides. */
    private static final float EDGE = 2.5F;
    private static final double CLOSER = 0.004;
    /** How much shows of the inside of a box. */
    private static final int INSIDE = 0x26000000;
    private static final int BACKDROP = 0xB0000000;
    private static final int PADDING = 2;

    static void box(AABB box, int color, boolean filled) {
        if (hidden) {
            return;
        }
        Gizmos.cuboid(box, GizmoStyle.stroke(PanelScreen.EDGE, LINE + 2 * EDGE));
        Gizmos.cuboid(new AABB(closer(box.getMinPosition()), closer(box.getMaxPosition())), filled ? GizmoStyle.strokeAndFill(color, LINE, color & 0xFFFFFF | INSIDE) : GizmoStyle.stroke(color, LINE));
    }

    static void arrow(Vec3 from, Vec3 to, int color) {
        if (hidden) {
            return;
        }
        Gizmos.arrow(from, to, PanelScreen.EDGE, LINE + 2 * EDGE);
        Gizmos.arrow(closer(from), closer(to), color, LINE);
    }

    /** Looks the same from where the player is, and keeps a line in front of its own edge. */
    private static Vec3 closer(Vec3 at) {
        return at.lerp(Minecraft.getInstance().gameRenderer.mainCamera().position(), CLOSER);
    }

    /** Draws names through everything, the nearest over the others. */
    static void labels(LevelRenderContext context, List<Label> labels) {
        if (hidden) {
            return;
        }
        final CameraRenderState camera = context.levelState().cameraRenderState;
        final Font font = Minecraft.getInstance().font;
        final List<Label> farthestFirst = labels.stream().sorted(Comparator.comparingDouble((Label label) -> label.at.distanceToSqr(camera.pos)).reversed()).toList();
        for (int index = 0; index < farthestFirst.size(); index++) {
            final Label label = farthestFirst.get(index);
            // Everything of one order is drawn before the next
            final OrderedSubmitNodeCollector collector = context.submitNodeCollector().order(index + 1);
            final float scale = label.scale / 16;
            final int width = font.width(label.text);
            context.poseStack().pushPose();
            context.poseStack().translate(label.at.x - camera.pos.x, label.at.y - camera.pos.y, label.at.z - camera.pos.z);
            context.poseStack().rotate(camera.orientation);
            context.poseStack().scale(scale, -scale, scale);
            collector.submitTextBackground(context.poseStack(), -width / 2F - PADDING, -PADDING, width / 2F + PADDING, font.lineHeight + PADDING - 1,
                    BACKDROP, Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT);
            collector.submitText(context.poseStack(), -width / 2F, 0, Component.literal(label.text).getVisualOrderText(), false,
                    Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT, label.color, 0, 0);
            context.poseStack().popPose();
        }
    }

    @Value
    static class Label {

        String text;
        Vec3 at;
        int color;
        float scale;
    }
}
