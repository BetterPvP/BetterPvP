package me.mykindos.betterpvp.buildmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** A button with an item before its label. Drawn as the game's own buttons, so a resource pack styles it. */
final class IconButton extends AbstractButton {

    static final int HEIGHT = 20;
    private static final int ICON = 16;
    private static final int GAP = 4;

    private final ItemStack icon;
    private final Runnable action;

    IconButton(int x, int y, int width, String icon, String label, Runnable action) {
        super(x, y, width, HEIGHT, Component.literal(label));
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
        final int label = Math.min(Minecraft.getInstance().font.width(getMessage()), getWidth() - ICON - 3 * GAP);
        final int x = getX() + (getWidth() - ICON - GAP - label) / 2;
        graphics.fakeItem(icon, x, getY() + (HEIGHT - ICON) / 2);
        // One that doesn't fit scrolls
        graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE)
                .acceptScrollingWithDefaultCenter(getMessage(), x + ICON + GAP, x + ICON + GAP + label, getY(), getY() + HEIGHT);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
