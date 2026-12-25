package me.mykindos.betterpvp.clans.display;

import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.core.utilities.UtilFont;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ObjectComponent;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("The drawing of the territory plate and the clanmate panel")
class ClanHudFrameTest {

    @Test
    @DisplayName("ends where it starts, so the client keeps it in place")
    void netZero() {
        final List<String> names = List.of("Hub", "Wilderness", "荒野", "The Long Forgotten Mountain Pass");
        for (final String name : names) {
            for (int mates = 0; mates <= ClanHudFrame.MAX_MATES; mates++) {
                assertEquals(0, read(draw(name, null, mates)).getLast().x, name + " with " + mates);
            }
        }
    }

    @Test
    @DisplayName("has a plate as wide as the name needs, the same on both sides")
    void plate() {
        final List<Glyph> small = read(draw("Hub", ClanRelation.ENEMY, 0));
        assertEquals(-40, only(small, '\uE020').x);
        assertEquals(20, only(small, '\uE021').x);
        assertEquals(IntStream.range(-20, 20).boxed().toList(), middle(small));
        final List<Glyph> stones = small.stream().filter(glyph -> glyph.code == '\uE022').toList();
        assertEquals(List.of(-33, 26), stones.stream().map(glyph -> glyph.x).toList());
        assertTrue(stones.stream().allMatch(stone -> ClanHudFrame.stone(ClanRelation.ENEMY).equals(stone.colour)));

        final String name = "The Long Forgotten Mountain Pass";
        final List<Glyph> wide = read(draw(name, null, 0));
        final int left = only(wide, '\uE020').x;
        final int right = only(wide, '\uE021').x;
        assertEquals(-left, right + 20);
        assertTrue(-left * 2 >= UtilFont.textWidth(name) + 37);
        assertEquals(IntStream.range(left + 20, right).boxed().toList(), middle(wide));
    }

    @Test
    @DisplayName("has a row for each clanmate, with a face at its height and a health bar")
    void panel() {
        final Component hud = draw("Hub", null, 3);
        final List<Glyph> glyphs = read(hud);
        assertEquals(4, only(glyphs, '\uE032').x);

        // 30 pixels of health on the second row.
        assertEquals(30, glyphs.stream().filter(glyph -> glyph.code >= '\uE048' && glyph.code < '\uE050')
                .mapToInt(glyph -> glyph.width).sum());

        // The shader's side of it: 5 bits in red, the rest in green, and the mark of the left edge in the low bits.
        final List<TextColor> faces = hud.children().stream().filter(ObjectComponent.class::isInstance).map(Component::color).toList();
        assertEquals(List.of(11, 29, 47), faces.stream().map(face -> face.red() >> 3 | (face.green() & 0xF8) << 2).toList());
        assertTrue(faces.stream().allMatch(face -> (face.red() & 7) == 5 && (face.green() & 7) == 2 && (face.blue() & 7) == 5));
    }

    @Test
    @DisplayName("cuts a name that would leave the panel")
    void longNames() {
        final Component hud = ClanHudFrame.draw(new ClanHudView("Hub", null,
                List.of(new ClanHudView.Mate(UUID.randomUUID(), "WWWWWWWWWWWWWWWW", 60))));

        final String shown = hud.children().stream()
                .filter(TextComponent.class::isInstance).map(TextComponent.class::cast)
                .map(TextComponent::content).filter(text -> text.startsWith("W")).findFirst().orElseThrow();
        assertEquals("WWWWWWWWW..", shown);
    }

    private static Component draw(String territory, ClanRelation relation, int mates) {
        return ClanHudFrame.draw(new ClanHudView(territory, relation, IntStream.range(0, mates)
                .mapToObj(mate -> new ClanHudView.Mate(UUID.randomUUID(), "Mate" + mate, 30)).toList()));
    }

    /** One glyph of the pack's font and where it starts. */
    private static final class Glyph {
        private final char code;
        private final int x;
        private final int width;
        private final TextColor colour;

        private Glyph(char code, int x, int width, TextColor colour) {
            this.code = code;
            this.x = x;
            this.width = width;
            this.colour = colour;
        }
    }

    private static List<Glyph> read(Component line) {
        final List<Glyph> glyphs = new ArrayList<>();
        int x = 0;
        for (final Component part : line.children()) {
            if (!(part instanceof TextComponent text)) {
                x += 8;
                continue;
            }
            if (!ClanHudFrame.FONT.equals(text.font())) {
                x += UtilFont.textWidth(text.content());
                continue;
            }
            for (final char code : text.content().toCharArray()) {
                if (code < '\uE010') {
                    x += 1 << (code - '\uE000');
                } else if (code < '\uE020') {
                    x -= 1 << (code - '\uE010');
                } else {
                    glyphs.add(new Glyph(code, x, width(code), text.color()));
                    x += width(code) + 1;
                }
            }
        }
        glyphs.add(new Glyph('\0', x, 0, null));
        return glyphs;
    }

    /** The widths tools/gui/hud_art.py draws in the pack. */
    private static int width(char code) {
        if (code < '\uE022') {
            return 20;
        }
        if (code < '\uE028') {
            return 7;
        }
        return code >= '\uE030' && code < '\uE040' ? 90 : 1 << (code % 8);
    }

    private static Glyph only(List<Glyph> glyphs, char code) {
        final List<Glyph> found = glyphs.stream().filter(glyph -> glyph.code == code).toList();
        assertEquals(1, found.size());
        return found.getFirst();
    }

    /** Every pixel column the plate's middle covers. */
    private static List<Integer> middle(List<Glyph> glyphs) {
        return glyphs.stream().filter(glyph -> glyph.code >= '\uE028' && glyph.code < '\uE030')
                .flatMap(glyph -> IntStream.range(glyph.x, glyph.x + glyph.width).boxed())
                .sorted().toList();
    }
}
