package me.mykindos.betterpvp.core.framework.statusbar;

import lombok.Value;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reads the frame the way the client does, glyph by glyph with the pack's widths, and checks where each piece lands.
 * Positions are in pixels from the hotbar's left edge.
 */
class StatusBarFrameTest {

    private static final TextColor BASE = TextColor.color(200, 100, 50);
    private static final TextColor BONUS = TextColor.color(250, 250, 0);
    private static final TextColor LOST = TextColor.color(90, 20, 20);
    private static final SkillSlots RANGER = new SkillSlots(
            List.of(SkillSlot.empty(SkillType.BOW), skill(SkillType.SWORD, 0.5), skill(SkillType.AXE, 0)),
            List.of(SkillSlot.empty(SkillType.PASSIVE_A), SkillSlot.empty(SkillType.PASSIVE_B), skill(SkillType.GLOBAL, 1)));
    private static final SkillSlots KNIGHT = new SkillSlots(
            List.of(skill(SkillType.SWORD, 0), skill(SkillType.AXE, 0)),
            List.of(skill(SkillType.PASSIVE_A, 0), skill(SkillType.PASSIVE_B, 0), skill(SkillType.GLOBAL, 0)));

    @Test
    void theLineAlwaysEndsOneHotbarFromItsStart() {
        for (SkillSlots skills : List.of(SkillSlots.NONE, RANGER, KNIGHT)) {
            for (final double health : List.of(0.0, 0.4, 7.0, 36.0, 41.5, 100.0)) {
                assertEquals(182, end(read(StatusBarFrame.draw(view(health, 36, 3).skills(skills).build(), Component.empty(), 0))));
            }
        }
        final Component queued = Component.text("x");
        final List<Glyph> glyphs = read(StatusBarFrame.draw(view(20, 36, 0).build(), queued, 7));
        assertEquals(182, end(glyphs));
        assertEquals(87, only(glyphs, 'x').getX(), "the message is centred on the hotbar");
    }

    @Test
    void healthFillsFromTheLeftWithTheLostPartAfterIt() {
        final List<Glyph> glyphs = read(StatusBarFrame.draw(view(18, 36, 0).trail(0.75).build(), Component.empty(), 0));

        assertEquals(range(1, 91), covered(glyphs, '\uE030', BASE));
        assertEquals(range(91, 136), covered(glyphs, '\uE038', LOST));
    }

    @Test
    void bonusHealthLiesOverTheEndOfTheBar() {
        final List<Glyph> glyphs = read(StatusBarFrame.draw(view(22, 20, 2).build(), Component.empty(), 0));

        assertEquals(range(1, 163), covered(glyphs, '\uE030', BASE));
        assertEquals(range(163, 181), covered(glyphs, '\uE030', BONUS));
    }

    @Test
    void aManaBoostLiesOverTheEndOfTheBar() {
        final List<Glyph> glyphs = read(StatusBarFrame.draw(view(20, 20, 0).mana(165).maxMana(150).build(), Component.empty(), 0));

        assertEquals(range(1, 163), covered(glyphs, '\uE040', TextColor.color(75, 151, 196)));
        assertEquals(range(163, 181), covered(glyphs, '\uE040', TextColor.color(154, 210, 234)));
    }

    @Test
    void marksMeasureEveryTwoHealthAndTheLongOnesEveryTen() {
        final List<Glyph> glyphs = read(StatusBarFrame.draw(view(36, 36, 0).build(), Component.empty(), 0));

        assertEquals(List.of(51, 101, 151), positions(glyphs, '\uE049'));
        assertEquals(17, positions(glyphs, '\uE048').size() + positions(glyphs, '\uE049').size());
        assertEquals(11, positions(glyphs, '\uE048').getFirst());
    }

    @Test
    void thePlateGrowsWithTheNumber() {
        assertTrue(has(read(StatusBarFrame.draw(view(36, 36, 0).build(), Component.empty(), 0)), '\uE028'));
        assertTrue(has(read(StatusBarFrame.draw(view(40, 36, 4).build(), Component.empty(), 0)), '\uE029'));
        assertTrue(has(read(StatusBarFrame.draw(view(112, 100, 12).build(), Component.empty(), 0)), '\uE02B'));
    }

    @Test
    void theBowSlotIsOnTheOutsideAndCooldownsShadeTheirSlot() {
        final List<Glyph> glyphs = read(StatusBarFrame.draw(view(36, 36, 0).skills(RANGER).build(), Component.empty(), 0));

        assertEquals(-67, only(glyphs, '\uE072').getX(), "the bow's empty sign");
        assertEquals(-47, only(glyphs, '\uE057').getX(), "half of the sword's cooldown is left");
        assertEquals(233, only(glyphs, '\uE05F').getX(), "all of the global's cooldown is left");
        assertTrue(has(glyphs, '\uE022') && has(glyphs, '\uE026'), "three slots on each side");
        assertEquals(List.of(-47, -27, 233), positions(glyphs, 'S'));

        final List<Glyph> knight = read(StatusBarFrame.draw(view(36, 36, 0).skills(KNIGHT).build(), Component.empty(), 0));
        assertEquals(List.of(-47, -27, 193, 213, 233), positions(knight, 'S'), "sword and axe stay where they were");
        assertTrue(has(knight, '\uE021'));
    }

    private static StatusBarView.StatusBarViewBuilder view(double health, double maxHealth, double bonus) {
        return StatusBarView.builder().health(health).maxHealth(maxHealth).bonusHealth(bonus)
                .palette(new HealthBarPalette(BASE, BONUS, LOST))
                .mana(75).maxMana(150)
                .skills(SkillSlots.NONE);
    }

    private static SkillSlot skill(SkillType type, double cooldown) {
        return SkillSlot.of(type, Key.key("betterpvp", "menu/gui/classes/skills/riposte"), cooldown);
    }

    /** One glyph and where it starts. A skill's icon reads as an S. */
    @Value
    private static class Glyph {
        char code;
        int x;
        int width;
        TextColor colour;
    }

    private static List<Glyph> read(Component line) {
        final List<Glyph> glyphs = new ArrayList<>();
        int x = 0;
        for (Component part : line.children()) {
            if (part instanceof TranslatableComponent icon) {
                assertEquals("hud.skill.riposte", icon.key());
                glyphs.add(new Glyph('S', x, 16, icon.color()));
                x += 17;
                continue;
            }
            final TextComponent text = (TextComponent) part;
            for (char code : text.content().toCharArray()) {
                if (code >= '\uE000' && code < '\uE010') {
                    x += 1 << (code - '\uE000');
                } else if (code >= '\uE010' && code < '\uE020') {
                    x -= 1 << (code - '\uE010');
                } else {
                    final int width = width(code);
                    glyphs.add(new Glyph(code, x, width, text.color()));
                    x += width + 1;
                }
            }
        }
        glyphs.add(new Glyph('\0', x, 0, null));
        return glyphs;
    }

    /** The widths tools/gui/hud_art.py draws in the pack. */
    private static int width(char code) {
        if (code < '\uE000') {
            return code == 'x' ? 6 : 5;
        }
        if (code < '\uE028') {
            return 77;
        }
        if (code < '\uE030') {
            return 178;
        }
        if (code < '\uE048') {
            return 1 << ((code - '\uE030') % 8);
        }
        return code < '\uE050' ? 1 : 16;
    }

    private static int end(List<Glyph> glyphs) {
        return glyphs.getLast().getX();
    }

    private static boolean has(List<Glyph> glyphs, char code) {
        return !positions(glyphs, code).isEmpty();
    }

    private static Glyph only(List<Glyph> glyphs, char code) {
        final List<Glyph> found = glyphs.stream().filter(glyph -> glyph.getCode() == code).toList();
        assertEquals(1, found.size());
        return found.getFirst();
    }

    private static List<Integer> positions(List<Glyph> glyphs, char code) {
        return glyphs.stream().filter(glyph -> glyph.getCode() == code).map(Glyph::getX).toList();
    }

    /** Every pixel column a row of fill pieces covers in one colour, twice if two pieces overlap. */
    private static List<Integer> covered(List<Glyph> glyphs, char pieces, TextColor colour) {
        return glyphs.stream()
                .filter(glyph -> glyph.getCode() >= pieces && glyph.getCode() < pieces + 8 && colour.equals(glyph.getColour()))
                .flatMap(glyph -> range(glyph.getX(), glyph.getX() + glyph.getWidth()).stream())
                .sorted()
                .toList();
    }

    private static List<Integer> range(int from, int to) {
        return IntStream.range(from, to).boxed().toList();
    }
}
