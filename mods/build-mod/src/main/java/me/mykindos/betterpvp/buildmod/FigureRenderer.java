package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Draws the models in menus. */
final class FigureRenderer extends PictureInPictureRenderer<FigureState> {

    private static final int FULL_LIGHT = 0xF000F0;

    @Override
    public Class<FigureState> getRenderStateClass() {
        return FigureState.class;
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2F;
    }

    @Override
    protected void renderToTexture(FigureState state, PoseStack pose, SubmitNodeCollector collector) {
        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
        // Up is down in a menu
        pose.scale(1, -1, -1);
        pose.rotate(state.turn());
        pose.translate(-state.middle().x, -state.middle().y, -state.middle().z);
        for (ModelFigure.Placed part : state.parts()) {
            pose.pushPose();
            pose.mulPose(part.getPlace());
            part.getItem().submit(pose, collector, FULL_LIGHT, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    @Override
    protected String getTextureLabel() {
        return "model in a menu";
    }
}
