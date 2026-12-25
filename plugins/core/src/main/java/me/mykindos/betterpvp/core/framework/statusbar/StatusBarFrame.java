package me.mykindos.betterpvp.core.framework.statusbar;

import me.mykindos.betterpvp.core.utilities.model.display.FontCanvas;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.List;

/**
 * Draws the frame around the hotbar as one action bar line: health with its number, mana, and the skill slots on both
 * sides.
 * <p>
 * Every position is in GUI pixels from the hotbar's left edge. The client centres the line on its width, so the line
 * always ends exactly one hotbar to the right of where it began. The pack draws each glyph at its final height in the
 * font {@code betterpvp:hud_bar} ({@code tools/gui/hud_art.py} there), and the codes below are the ones it uses.
 */
final class StatusBarFrame {

    static final Key FONT = FontCanvas.font("hud_bar");
    static final int HOTBAR_WIDTH = 182;

    // Each of these is the first of a row of glyphs whose sizes are powers of two.
    private static final char FORWARD = '\uE000';
    private static final char BACK = '\uE010';
    private static final char HEALTH = '\uE030';
    private static final char FLAT = '\uE038';
    private static final char MANA = '\uE040';

    private static final char LEFT_WING = '\uE020';
    private static final char RIGHT_WING = '\uE024';
    private static final char CORE = '\uE028';
    private static final char SHORT_MARK = '\uE048';
    private static final char LONG_MARK = '\uE049';
    private static final char SHADE = '\uE050';

    private static final int LEFT_WING_X = -75;
    private static final int CORE_X = 2;
    private static final int RIGHT_WING_X = 180;
    private static final int WING_WIDTH = 77;
    private static final int BAR_X = 1;
    private static final int BAR_WIDTH = 180;
    private static final int SLOT_PITCH = 20;
    private static final int LEFT_ICONS_END = -7;
    private static final int RIGHT_ICONS_X = 193;
    private static final int ICON_SIZE = 16;
    private static final int DIGIT_ADVANCE = 6;
    /** The widths of the plate behind the number, one core glyph for each. */
    private static final int[] PLATES = {46, 58, 70, 82};
    private static final int PLATE_PADDING = 16;

    private static final int MARK_EVERY = 2;
    private static final int LONG_MARK_EVERY = 10;

    private static final TextColor PLAIN = TextColor.color(0xFFFFFF);
    private static final TextColor NUMBER = TextColor.color(255, 226, 186);
    private static final ShadowColor NUMBER_SHADOW = ShadowColor.shadowColor(63, 56, 46, 255);
    private static final TextColor MARK_ON_EMPTY = TextColor.color(74, 62, 55);
    private static final TextColor MANA_BLUE = TextColor.color(75, 151, 196);
    private static final TextColor MANA_BOOST = TextColor.color(154, 210, 234);
    /** How dark a mark is on the filled part, as a share of the fill's colour. */
    private static final double MARK_SHARE = 0.2;

    private final TextComponent.Builder line = Component.text();
    private final StringBuilder run = new StringBuilder();
    private TextColor colour = PLAIN;
    private int cursor;

    private StatusBarFrame() {
    }

    /**
     * @param queued a message to centre above the frame
     * @param queuedWidth how wide the client draws it, 0 for no message
     */
    static Component draw(StatusBarView view, Component queued, int queuedWidth) {
        final StatusBarFrame frame = new StatusBarFrame();
        final String number = ceil(view.getHealth()) + "/" + ceil(view.getMaxHealth());
        final String bonus = view.getBonusHealth() > 0 ? "+" + ceil(view.getBonusHealth()) : "";
        final int numberWidth = (number.length() + bonus.length()) * DIGIT_ADVANCE - 1;

        frame.iron(view.getSkills(), numberWidth);
        frame.health(view);
        frame.mana(view);
        frame.number(number, bonus, numberWidth, view.getPalette().getBonus());
        frame.skills(view.getSkills().getLeft(), LEFT_ICONS_END - SLOT_PITCH * view.getSkills().getLeft().size());
        frame.skills(view.getSkills().getRight(), RIGHT_ICONS_X);
        if (queuedWidth > 0) {
            frame.moveTo((HOTBAR_WIDTH - queuedWidth) / 2);
            frame.append(queued, queuedWidth);
        }
        frame.moveTo(HOTBAR_WIDTH);
        frame.flush();
        return frame.line.shadowColor(ShadowColor.none()).build();
    }

    private void iron(SkillSlots skills, int numberWidth) {
        glyph(LEFT_WING_X, wing(LEFT_WING, skills.getLeft()), WING_WIDTH, PLAIN);
        int plate = 0;
        while (plate < PLATES.length - 1 && PLATES[plate] < numberWidth + PLATE_PADDING) {
            plate++;
        }
        glyph(CORE_X, (char) (CORE + plate), RIGHT_WING_X - CORE_X, PLAIN);
        glyph(RIGHT_WING_X, wing(RIGHT_WING, skills.getRight()), WING_WIDTH, PLAIN);
    }

    private static char wing(char first, List<SkillSlot> slots) {
        return (char) (first + switch (slots.size()) {
            case 0 -> 0;
            case 2 -> 1;
            case 3 -> 2;
            default -> throw new IllegalArgumentException("The pack draws no wing with " + slots.size() + " slots");
        });
    }

    // Bonus health lies over the end of the bar, because it is what a hit takes first.
    private void health(StatusBarView view) {
        final HealthBarPalette palette = view.getPalette();
        final int filled = pixels(view.getHealth() / view.getMaxHealth());
        final int bonus = pixels(Math.max(0, view.getHealth() - view.getMaxHealth()) / view.getMaxHealth());
        final int trail = Math.max(filled, pixels(view.getTrail()));
        fill(HEALTH, 0, filled - bonus, palette.getBase());
        fill(HEALTH, filled - bonus, filled, palette.getBonus());
        fill(FLAT, filled, trail, palette.getLost());

        final TextColor onFill = TextColor.color(
                (int) (palette.getBase().red() * MARK_SHARE),
                (int) (palette.getBase().green() * MARK_SHARE),
                (int) (palette.getBase().blue() * MARK_SHARE));
        for (int health = MARK_EVERY; health < view.getMaxHealth(); health += MARK_EVERY) {
            final int x = pixels(health / view.getMaxHealth());
            glyph(BAR_X + x, health % LONG_MARK_EVERY == 0 ? LONG_MARK : SHORT_MARK, 1, x < trail ? onFill : MARK_ON_EMPTY);
        }
    }

    // A boost lies over the end of the bar too, and drains first.
    private void mana(StatusBarView view) {
        final int filled = pixels(view.getMana() / view.getMaxMana());
        final int boost = pixels(Math.max(0, view.getMana() - view.getMaxMana()) / view.getMaxMana());
        fill(MANA, 0, filled - boost, MANA_BLUE);
        fill(MANA, filled - boost, filled, MANA_BOOST);
    }

    private void number(String number, String bonus, int width, TextColor bonusColour) {
        moveTo(HOTBAR_WIDTH / 2 - width / 2);
        text(number, NUMBER);
        if (!bonus.isEmpty()) {
            text(bonus, bonusColour);
        }
    }

    private void skills(List<SkillSlot> slots, int x) {
        for (int i = 0; i < slots.size(); i++) {
            final SkillSlot slot = slots.get(i);
            final int left = x + SLOT_PITCH * i;
            moveTo(left);
            append(slot.getIcon().font(FONT).color(PLAIN), ICON_SIZE + 1);
            final int shade = (int) Math.ceil(Math.clamp(slot.getCooldown(), 0, 1) * ICON_SIZE);
            if (shade > 0) {
                glyph(left, (char) (SHADE + shade - 1), ICON_SIZE, PLAIN);
            }
        }
    }

    private static int pixels(double share) {
        return (int) Math.round(Math.clamp(share, 0, 1) * BAR_WIDTH);
    }

    private static int ceil(double value) {
        return (int) Math.ceil(value);
    }

    /** Covers the bar from one pixel to another with as few pieces as possible. */
    private void fill(char pieces, int from, int to, TextColor colour) {
        int x = from;
        while (x < to) {
            final int power = Math.min(7, 31 - Integer.numberOfLeadingZeros(to - x));
            glyph(BAR_X + x, (char) (pieces + power), 1 << power, colour);
            x += 1 << power;
        }
    }

    private void glyph(int x, char glyph, int width, TextColor colour) {
        moveTo(x);
        colour(colour);
        run.append(glyph);
        cursor += width + 1;
    }

    private void text(String text, TextColor colour) {
        flush();
        line.append(Component.text(text, colour).font(FONT).shadowColor(NUMBER_SHADOW));
        cursor += text.length() * DIGIT_ADVANCE;
    }

    private void append(Component component, int advance) {
        flush();
        line.append(component);
        cursor += advance;
    }

    private void moveTo(int x) {
        final int distance = Math.abs(x - cursor);
        final char spaces = x > cursor ? FORWARD : BACK;
        for (int power = 0; distance >> power > 0; power++) {
            if ((distance >> power & 1) == 1) {
                run.append((char) (spaces + power));
            }
        }
        cursor = x;
    }

    private void colour(TextColor next) {
        if (!next.equals(colour)) {
            flush();
            colour = next;
        }
    }

    private void flush() {
        if (!run.isEmpty()) {
            line.append(Component.text(run.toString(), colour).font(FONT));
            run.setLength(0);
        }
    }
}
