package me.mykindos.betterpvp.buildmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** One of a few options beside each other, of which the chosen one is lit. */
final class ChoiceButton extends AbstractButton {

    private static final int CHOSEN_EDGE = 0xFFE8963C;
    private static final int CHOSEN_FILL = 0xFF85320F;

    private final boolean chosen;
    private final Runnable action;

    ChoiceButton(int x, int y, int width, int height, Component label, boolean chosen, Runnable action) {
        super(x, y, width, height, label);
        this.chosen = chosen;
        this.action = action;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        action.run();
    }

    /** The screen makes its buttons again when one is chosen, so it says what has the focus then. */
    @Override
    public boolean shouldTakeFocusAfterInteraction() {
        return false;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        final int plain = active && isHoveredOrFocused() ? PanelScreen.WHITE : PanelScreen.IRON;
        graphics.fill(getX(), getY(), getRight(), getBottom(), PanelScreen.EDGE);
        graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, chosen ? CHOSEN_EDGE : plain);
        graphics.fill(getX() + 2, getY() + 2, getRight() - 2, getBottom() - 2, chosen ? CHOSEN_FILL : PanelScreen.FILL);
        final Font font = Minecraft.getInstance().font;
        // Capitals are 7 high
        graphics.centeredText(font, font.plainSubstrByWidth(getMessage().getString(), getWidth() - 8),
                getX() + getWidth() / 2, getY() + (getHeight() - 7 + 1) / 2, active ? PanelScreen.WHITE : PanelScreen.GRAY);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
