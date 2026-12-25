package me.mykindos.betterpvp.buildmod;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** Shows a value and opens the list to pick another. */
final class ValueButton extends AbstractButton {

    private static final int FILL = 0xFF4A3D35;

    private final Supplier<String> value;
    private final Runnable action;

    ValueButton(int width, int height, Component label, Supplier<String> value, Runnable action) {
        super(0, 0, width, height, label);
        this.value = value;
        this.action = action;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        action.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(getX(), getY(), getRight(), getBottom(), PanelScreen.EDGE);
        graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, isHoveredOrFocused() ? PanelScreen.WHITE : PanelScreen.IRON);
        graphics.fill(getX() + 2, getY() + 2, getRight() - 2, getBottom() - 2, FILL);
        final Font font = Minecraft.getInstance().font;
        final String shown = value.get();
        final Component text = shown.isEmpty() ? Component.translatable("betterpvp-build.datapoint.choose")
                : Component.literal(font.plainSubstrByWidth(shown, getWidth() - 24));
        // Capitals are 7 high
        final int textY = getY() + (getHeight() - 7 + 1) / 2;
        graphics.text(font, text, getX() + 7, textY, shown.isEmpty() ? PanelScreen.ORANGE : PanelScreen.WHITE);
        graphics.text(font, "v", getRight() - 13, textY - 1, PanelScreen.CREAM);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
