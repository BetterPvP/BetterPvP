package me.mykindos.betterpvp.buildmod;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;

/** A square button with an item on it and its label above it. Drawn as the game's own buttons, so a resource pack styles it. */
final class IconButton extends AbstractButton {

    static final int SIZE = 20;
    private static final int ICON = 16;
    /** From the edge of a tooltip to its text. */
    private static final int TOOLTIP_EDGE = 4;

    private final ItemStack icon;
    private final Runnable action;

    IconButton(int x, int y, String icon, String label, Runnable action) {
        super(x, y, SIZE, SIZE, Component.literal(label));
        this.icon = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(icon)));
        this.action = action;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        action.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        extractDefaultSprite(graphics);
        final int inset = (SIZE - ICON) / 2;
        graphics.fakeItem(icon, getX() + inset, getY() + inset);
        if (isHoveredOrFocused()) {
            graphics.setTooltipForNextFrame(Minecraft.getInstance().font, List.of(getMessage().getVisualOrderText()),
                    (screenWidth, screenHeight, x, y, width, height) ->
                            new Vector2i(getX() + TOOLTIP_EDGE, getY() - height - TOOLTIP_EDGE - 2),
                    mouseX, mouseY, true);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
