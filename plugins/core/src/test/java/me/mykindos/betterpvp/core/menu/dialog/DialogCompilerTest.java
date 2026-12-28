package me.mykindos.betterpvp.core.menu.dialog;

import me.mykindos.betterpvp.core.utilities.Resources;
import me.mykindos.betterpvp.core.utilities.UtilFont;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.DataComponentValue;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("DialogCompiler")
class DialogCompilerTest {

    private static Component ui(String text) {
        return Component.text(text).font(Resources.Font.UI);
    }

    private static boolean isNewline(Component child) {
        return child instanceof TextComponent text && text.content().equals("\n");
    }

    private static int indexOf(List<Component> children, String content) {
        for (int i = 0; i < children.size(); i++) {
            if (children.get(i) instanceof TextComponent text && text.content().equals(content)) {
                return i;
            }
        }
        throw new AssertionError("No child with content " + content);
    }

    /** Line index and the advance from the line start up to the child at {@code index}. */
    private static int[] position(List<Component> children, int index) {
        int line = 0;
        int advance = 0;
        for (int i = 0; i < index; i++) {
            if (isNewline(children.get(i))) {
                line++;
                advance = 0;
            } else {
                advance += UtilFont.componentWidth(children.get(i));
            }
        }
        return new int[]{line, advance};
    }

    @Test
    @DisplayName("AC1: an element at (x, y) starts x pixels into the line holding y, in the offset font for the rest")
    void ac1_elementLandsAtItsPosition() {
        final DialogCanvas canvas = new DialogCanvas(200);
        canvas.text(37, 20, ui("Tab"));

        final List<Component> children = DialogCompiler.body(canvas, index -> null).children();
        final int index = indexOf(children, "Tab");
        final int[] position = position(children, index);

        assertEquals(2, position[0]);
        assertEquals(37, position[1]);
        assertEquals(Key.key("betterpvp", "vanilla/down_2"), children.get(index).font());
    }

    @Test
    @DisplayName("AC2: elements on one line compile left to right and each lands at its own x")
    void ac2_lineCompilesLeftToRight() {
        final DialogCanvas canvas = new DialogCanvas(200);
        canvas.text(50, 0, ui("B"));
        canvas.text(10, 0, ui("A"));

        final List<Component> children = DialogCompiler.body(canvas, index -> null).children();
        final int a = indexOf(children, "A");
        final int b = indexOf(children, "B");

        assertTrue(a < b);
        assertEquals(10, position(children, a)[1]);
        assertEquals(50, position(children, b)[1]);
    }

    @Test
    @DisplayName("AC3: the backdrop title has zero net advance and no shadow")
    void ac3_backdropIsZeroAdvanceWithoutShadow() {
        final DialogCanvas backdrop = new DialogCanvas(200);
        backdrop.text(30, 0, ui("Skills"));

        final Component title = DialogCompiler.backdrop(backdrop, 200);
        final List<Component> children = title.children();

        assertEquals(0, UtilFont.componentWidth(title));
        assertEquals(ShadowColor.none(), title.shadowColor());
        // The title draws from 15 px left of the screen centre, the canvas from half its width left of it.
        assertEquals(30 - 100 + 15, position(children, indexOf(children, "Skills"))[1]);
    }

    @Test
    @DisplayName("AC18: hover art travels in an item tooltip with the invisible tooltip style")
    void ac18_hoverArtCompilesToInvisibleTooltip() {
        final DialogCanvas canvas = new DialogCanvas(200);
        canvas.art(10, 0, '\uE004', 80, 20).hover(Component.text('\uE007').font(Key.key("betterpvp", "ui")), 81);

        final List<Component> children = DialogCompiler.body(canvas, index -> null).children();
        final HoverEvent<?> hover = children.get(indexOf(children, "\uE004")).hoverEvent();

        assertEquals(HoverEvent.Action.SHOW_ITEM, hover.action());
        final Map<Key, DataComponentValue> components = ((HoverEvent.ShowItem) hover.value()).dataComponents();
        assertEquals(BinaryTagHolder.binaryTagHolder("\"betterpvp:hover\""), components.get(Key.key("tooltip_style")));
        assertTrue(((BinaryTagHolder) components.get(Key.key("custom_name"))).string().contains("\uE007"));
    }

    @Test
    @DisplayName("hover art and a tooltip travel together, and the art adds no width to the tooltip")
    void hoverArtLeavesTheTooltipItsWidth() {
        final Component tooltip = Component.text("Near Isles\nOn your own ship");
        final DialogCanvas canvas = new DialogCanvas(200);
        canvas.art(10, 0, '\uE004', 80, 20).hover(Component.text('\uE007').font(Key.key("betterpvp", "ui")), 81).tooltip(tooltip);

        final List<Component> children = DialogCompiler.body(canvas, index -> null).children();
        final HoverEvent<?> hover = children.get(indexOf(children, "\uE004")).hoverEvent();

        assertEquals(HoverEvent.Action.SHOW_TEXT, hover.action());
        final List<Component> shown = ((Component) hover.value()).children();
        final TextColor size = shown.getFirst().color();
        assertEquals(List.of(5, 3, 5), List.of(size.red() & 7, size.green() & 7, size.blue() & 7), "the shader's signature");
        assertEquals(Math.ceilDiv(UtilFont.componentWidth(Component.text("On your own ship")), 8), size.red() >> 3);
        assertEquals(2, size.green() >> 3);
        assertEquals(0, size.blue() >> 3);
        assertEquals(Component.translatable("space.-81").font(Resources.Font.SPACE), shown.get(1));
        assertEquals(tooltip, shown.get(2));
    }

    @Test
    @DisplayName("space on lower lines carries the click of a taller element above, so the client finds it last")
    void spaceBelowTallElementKeepsItsClick() {
        final DialogCanvas canvas = new DialogCanvas(200);
        final CanvasElement button = canvas.art(40, 4, '\uE004', 100, 20).onClick((player, inputs) -> { });
        final Key key = Key.key("betterpvp", "dialog/1/0");

        final List<Component> children = DialogCompiler.body(canvas, index -> index == 0 ? key : null).children();
        int line = 0;
        int advance = 0;
        final int[] covered = new int[3];
        for (Component child : children) {
            if (isNewline(child)) {
                line++;
                advance = 0;
                continue;
            }
            final int width = UtilFont.componentWidth(child);
            if (line > 0 && child.clickEvent() != null) {
                assertEquals(40, advance);
                covered[line] += width;
            }
            advance += width;
        }

        assertEquals(button.getWidth(), covered[1]);
        assertEquals(button.getWidth(), covered[2]);
    }

    @Test
    @DisplayName("where two tall clickable elements overlap, space on lower lines carries the click of the one placed first")
    void spaceBelowOverlappingElementsGoesToTheFirst() {
        final DialogCanvas canvas = new DialogCanvas(200);
        canvas.art(100, 9, '\uE004', 60, 27).onClick((player, inputs) -> { });
        canvas.art(40, 0, '\uE005', 100, 36).onClick((player, inputs) -> { });

        final List<Component> children = DialogCompiler.body(canvas, index -> Key.key("betterpvp", "dialog/1/" + index)).children();
        int line = 0;
        final StringBuilder lowest = new StringBuilder();
        for (Component child : children) {
            if (isNewline(child)) {
                line++;
            } else if (line == 3 && child.clickEvent() != null) {
                lowest.append(UtilFont.componentWidth(child)).append(child.clickEvent().payload().toString().contains("dialog/1/0") ? " first " : " second ");
            }
        }

        // Art is one pixel wider than it was placed
        assertEquals("60 second 61 first ", lowest.toString());
    }

    @Test
    @DisplayName("one line is as wide as art that reaches the right edge measures, so the client never wraps that art")
    void artAtTheRightEdgeHasALineAsWide() {
        final DialogCanvas canvas = new DialogCanvas(200, 18);
        final CanvasElement art = canvas.art(100, 0, '\uE004', 100, 9);

        final List<Component> children = DialogCompiler.body(canvas, index -> null).children();

        assertEquals(201, art.getX() + art.getWidth());
        assertEquals(201, position(children, children.size())[1]);
    }

    @Test
    @DisplayName("AC4: the body has enough lines for the lowest element to fit inside it")
    void ac4_bodyFitsTallestElement() {
        final DialogCanvas canvas = new DialogCanvas(200);
        canvas.place(0, 30, ui("x"), 10, 40);

        final Component body = DialogCompiler.body(canvas, index -> null);
        final long newlines = body.children().stream().filter(DialogCompilerTest::isNewline).count();

        assertEquals(8, DialogCompiler.lines(canvas));
        assertEquals(7, newlines);
    }
}
