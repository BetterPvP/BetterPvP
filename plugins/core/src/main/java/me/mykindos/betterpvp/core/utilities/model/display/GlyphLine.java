package me.mykindos.betterpvp.core.utilities.model.display;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * One line of HUD glyphs placed by their position in GUI pixels from where the line starts.
 * <p>
 * It draws in a font from {@code tools/gui/hud_art.py} in the pack. Those fonts have spaces of their own, and draw every
 * glyph at its final height. Neighbouring glyphs of one colour share a component, which keeps the packet small. Glyphs
 * draw in the order they are added, so later ones cover earlier ones.
 */
public final class GlyphLine {

    // Each of these is the first of a row of spaces whose sizes are powers of two.
    private static final char FORWARD = '\uE000';
    private static final char BACK = '\uE010';

    private final Key font;
    private final TextComponent.Builder line = Component.text();
    private final StringBuilder run = new StringBuilder();
    private TextColor colour;
    private int cursor;

    public GlyphLine(Key font) {
        this.font = font;
    }

    public void moveTo(int x) {
        final int distance = Math.abs(x - cursor);
        final char spaces = x > cursor ? FORWARD : BACK;
        for (int power = 0; distance >> power > 0; power++) {
            if ((distance >> power & 1) == 1) {
                run.append((char) (spaces + power));
            }
        }
        cursor = x;
    }

    /** Draws a glyph of the font at {@code x}. The client moves on by its width and one pixel. */
    public void glyph(int x, char glyph, int width, TextColor colour) {
        moveTo(x);
        if (!colour.equals(this.colour)) {
            flush();
            this.colour = colour;
        }
        run.append(glyph);
        cursor += width + 1;
    }

    /**
     * Covers a stretch with as few pieces as possible.
     *
     * @param pieces the first of a row of glyphs whose widths are powers of two
     * @param largest the power of two of the widest piece in the row
     */
    public void fill(char pieces, int largest, int from, int to, TextColor colour) {
        int x = from;
        while (x < to) {
            final int power = Math.min(largest, 31 - Integer.numberOfLeadingZeros(to - x));
            glyph(x, (char) (pieces + power), 1 << power, colour);
            x += 1 << power;
        }
    }

    /** Draws a component in a font and colour of its own at {@code x}. */
    public void append(int x, Component component, int advance) {
        moveTo(x);
        flush();
        line.append(component);
        cursor += advance;
    }

    /** Ends the line at {@code x}. Only components with a shadow of their own have one. */
    public Component endAt(int x) {
        moveTo(x);
        flush();
        return line.shadowColor(ShadowColor.none()).build();
    }

    private void flush() {
        if (!run.isEmpty()) {
            line.append(Component.text(run.toString(), colour).font(font));
            run.setLength(0);
        }
    }
}
