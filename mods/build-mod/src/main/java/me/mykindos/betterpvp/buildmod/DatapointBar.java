package me.mykindos.betterpvp.buildmod;

import java.util.List;
import java.util.Locale;
import lombok.Value;
import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.Shape;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** The bar with a slot for each shape and one for models, in the place of the hotbar. */
@UtilityClass
class DatapointBar {

    /** Behind the shapes, and a little away from them. */
    static final int MODELS = Shape.values().length;
    static final int SLOTS = MODELS + 1;
    private static final int APART = 6;

    private static final int SLOT = 26;
    private static final int HEIGHT = 18;
    private static final int GAP = 2;
    private static final int ICON = 12;
    private static final int SLOT_FILL = 0xFF231C1A;
    private static final int CHOSEN_FILL = 0xFF4A1A0C;
    private static final int LABEL_FILL = 0xD7120E0E;

    private static final int TOOL = 20;
    /** The hearts are as wide as the hotbar. */
    private static final int HALF_HOTBAR = 91;

    /** The tools left of the hearts, each with its key over it, and where the player is. */
    static void extractTools(GuiGraphicsExtractor graphics, List<Tool> tools) {
        final Minecraft client = Minecraft.getInstance();
        final int left = graphics.guiWidth() / 2 - HALF_HOTBAR - 8 - tools.size() * (TOOL + GAP);
        extractRow(graphics, tools, left);
        final String at = String.format(Locale.ROOT, "%.1f  %.1f  %.1f", client.player.getX(), client.player.getY(), client.player.getZ());
        label(graphics, at, left + client.font.width(at) / 2 + 4, graphics.guiHeight() - TOOL - 29);
    }

    /** What can be hidden, right of the food. */
    static void extractSwitches(GuiGraphicsExtractor graphics, List<Tool> switches) {
        extractRow(graphics, switches, graphics.guiWidth() / 2 + HALF_HOTBAR + 8 + GAP);
    }

    private static void extractRow(GuiGraphicsExtractor graphics, List<Tool> tools, int left) {
        final int top = graphics.guiHeight() - TOOL - 3;
        for (int index = 0; index < tools.size(); index++) {
            final Tool tool = tools.get(index);
            final int x = left + index * (TOOL + GAP);
            graphics.fill(x, top, x + TOOL, top + TOOL, PanelScreen.EDGE);
            graphics.fill(x + 1, top + 1, x + TOOL - 1, top + TOOL - 1, tool.lit ? PanelScreen.ORANGE : PanelScreen.IRON);
            graphics.fill(x + 2, top + 2, x + TOOL - 2, top + TOOL - 2, tool.lit ? CHOSEN_FILL : SLOT_FILL);
            icon(graphics, tool.icon, x + (TOOL - ICON) / 2, top + (TOOL - ICON) / 2);
            label(graphics, Minecraft.getInstance().font.plainSubstrByWidth(tool.key.getTranslatedKeyMessage().getString(), TOOL), x + TOOL / 2, top - 12);
        }
    }

    private static void icon(GuiGraphicsExtractor graphics, String name, int x, int y) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("betterpvp-build", "textures/gui/" + name + ".png"), x, y, 0, 0, ICON, ICON, ICON, ICON);
    }

    private static void label(GuiGraphicsExtractor graphics, String text, int middle, int y) {
        final Font font = Minecraft.getInstance().font;
        final int half = font.width(text) / 2;
        graphics.fill(middle - half - 4, y - 3, middle + half + 4, y + 10, LABEL_FILL);
        graphics.centeredText(font, text, middle, y, PanelScreen.WHITE);
    }

    static void extract(GuiGraphicsExtractor graphics, int chosen, Component label, ItemStack inHand) {
        final int wide = SLOTS * (SLOT + GAP) - GAP + APART;
        final int left = (graphics.guiWidth() - wide) / 2;
        final int top = graphics.guiHeight() - HEIGHT - 3;
        graphics.fill(left - 3, top - 3, left + wide + 3, top + HEIGHT + 3, PanelScreen.EDGE);
        graphics.fill(left - 2, top - 2, left + wide + 2, top + HEIGHT + 2, PanelScreen.IRON_SHADE);
        for (int slot = 0; slot < SLOTS; slot++) {
            final int x = left + slot * (SLOT + GAP) + (slot == MODELS ? APART : 0);
            final boolean lit = slot == chosen;
            graphics.fill(x, top, x + SLOT, top + HEIGHT, lit ? PanelScreen.ORANGE : PanelScreen.EDGE);
            graphics.fill(x + 1, top + 1, x + SLOT - 1, top + HEIGHT - 1, lit ? CHOSEN_FILL : SLOT_FILL);
            icon(graphics, slot == MODELS ? "model" : Shape.values()[slot].name().toLowerCase(Locale.ROOT), x + (SLOT - ICON) / 2, top + (HEIGHT - ICON) / 2);
        }
        // Health and food show above the bar in survival
        final int labelY = Minecraft.getInstance().gameMode.canHurtPlayer() ? top - 35 : top - 16;
        label(graphics, label.getString(), graphics.guiWidth() / 2, labelY);
        if (!inHand.isEmpty()) {
            graphics.fakeItem(inHand, graphics.guiWidth() / 2 - Minecraft.getInstance().font.width(label) / 2 - 23, labelY - 5);
        }
    }

    @Value
    static class Tool {

        KeyMapping key;
        String icon;
        /** Whether it is on. */
        boolean lit;
    }
}
