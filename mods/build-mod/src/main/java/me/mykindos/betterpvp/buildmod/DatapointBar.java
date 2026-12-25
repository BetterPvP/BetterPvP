package me.mykindos.betterpvp.buildmod;

import java.util.Locale;
import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.Shape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The bar with a slot for each shape, in the place of the hotbar. */
@UtilityClass
class DatapointBar {

    private static final int SLOT = 26;
    private static final int HEIGHT = 18;
    private static final int GAP = 2;
    private static final int ICON = 12;
    private static final int SLOT_FILL = 0xFF231C1A;
    private static final int CHOSEN_FILL = 0xFF4A1A0C;
    private static final int LABEL_FILL = 0xD7120E0E;

    static void extract(GuiGraphicsExtractor graphics, Shape chosen, Component label) {
        final Font font = Minecraft.getInstance().font;
        final int wide = Shape.values().length * (SLOT + GAP) - GAP;
        final int left = (graphics.guiWidth() - wide) / 2;
        final int top = graphics.guiHeight() - HEIGHT - 3;
        graphics.fill(left - 3, top - 3, left + wide + 3, top + HEIGHT + 3, PanelScreen.EDGE);
        graphics.fill(left - 2, top - 2, left + wide + 2, top + HEIGHT + 2, PanelScreen.IRON_SHADE);
        for (Shape shape : Shape.values()) {
            final int x = left + shape.ordinal() * (SLOT + GAP);
            final boolean lit = shape == chosen;
            graphics.fill(x, top, x + SLOT, top + HEIGHT, lit ? PanelScreen.ORANGE : PanelScreen.EDGE);
            graphics.fill(x + 1, top + 1, x + SLOT - 1, top + HEIGHT - 1, lit ? CHOSEN_FILL : SLOT_FILL);
            graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("betterpvp-build", "textures/gui/" + shape.name().toLowerCase(Locale.ROOT) + ".png"),
                    x + (SLOT - ICON) / 2, top + (HEIGHT - ICON) / 2, 0, 0, ICON, ICON, ICON, ICON);
        }
        final int half = font.width(label) / 2;
        final int middle = graphics.guiWidth() / 2;
        // Health and food show above the bar in survival
        final int labelY = Minecraft.getInstance().gameMode.canHurtPlayer() ? top - 35 : top - 16;
        graphics.fill(middle - half - 4, labelY - 3, middle + half + 4, labelY + 10, LABEL_FILL);
        graphics.centeredText(font, label, middle, labelY, PanelScreen.WHITE);
    }
}
