package me.mykindos.betterpvp.clans.display;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.core.utilities.UtilFont;
import me.mykindos.betterpvp.core.utilities.model.display.FontCanvas;
import me.mykindos.betterpvp.core.utilities.model.display.GlyphLine;
import me.mykindos.betterpvp.core.utilities.model.display.HudAnchor;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Draws the top of the screen as the name of a boss bar: the plate that names the territory and the panel of clanmates.
 * <p>
 * Positions are in GUI pixels from the middle of the screen. The line ends where it starts, so the client centres that
 * point. The panel is marked with {@link HudAnchor#LEFT}, which makes the pack move it to the left edge, so its positions
 * count from there. The codes are the ones {@code tools/gui/hud_art.py} in the pack draws.
 */
@UtilityClass
class ClanHudFrame {

    static final Key FONT = FontCanvas.font("hud_top");
    /** The panels the pack draws go up to this many clanmates. */
    static final int MAX_MATES = 5;
    static final int HEALTH_WIDTH = 60;

    private static final char PLATE_LEFT = '\uE020';
    private static final char PLATE_RIGHT = '\uE021';
    private static final char STONE = '\uE022';
    private static final char PLATE_MIDDLE = '\uE028';
    private static final char PANEL = '\uE030';
    private static final char MATE_HEALTH = '\uE040';
    private static final int HEALTH_CODES_PER_ROW = 8;

    private static final int PLATE_MIN_WIDTH = 80;
    private static final int PLATE_PADDING = 38;
    private static final int PLATE_CAP = 20;
    private static final int STONE_INSET = 7;
    private static final int STONE_WIDTH = 7;

    /** The pack keeps marked glyphs 2 pixels off the edge, so the panel is 6 pixels from it. */
    private static final int PANEL_X = 4;
    private static final int PANEL_WIDTH = 90;
    private static final int FACE_X = PANEL_X + 8;
    private static final int FACE_WIDTH = 8;
    private static final int NAME_X = PANEL_X + 21;
    private static final int NAME_WIDTH = 62;
    private static final String CUT = "..";
    /** How far below the boss bar's name the first face is, and each next one below that. */
    private static final int FIRST_FACE_DROP = 11;
    private static final int ROW_HEIGHT = 18;

    private static final TextColor PLAIN = TextColor.color(0xFFFFFF);
    // The low 3 bits of these two are (5, 6, 5), which the pack's text shader takes as the sign to drop them onto the plate.
    private static final TextColor TERRITORY = TextColor.color(253, 230, 189);
    private static final ShadowColor TERRITORY_SHADOW = ShadowColor.shadowColor(61, 54, 45, 255);
    private static final TextColor MATE_NAME = TextColor.color(HudAnchor.LEFT.mark(0xFFE2BA));
    private static final ShadowColor MATE_NAME_SHADOW = ShadowColor.shadowColor(0xFF000000 | HudAnchor.LEFT.mark(0x3F382E));
    private static final TextColor HEALTH = TextColor.color(HudAnchor.LEFT.mark(0xD8432E));

    static Component draw(ClanHudView view) {
        final GlyphLine line = new GlyphLine(FONT);
        plate(line, view);
        if (!view.getMates().isEmpty()) {
            panel(line, view.getMates());
        }
        return line.endAt(0);
    }

    private static void plate(GlyphLine line, ClanHudView view) {
        final int advance = UtilFont.textWidth(view.getTerritory());
        final int nameWidth = advance - 1;
        final int width = Math.ceilDiv(Math.max(PLATE_MIN_WIDTH, nameWidth + PLATE_PADDING), 2) * 2;
        final int left = -width / 2;
        final int right = width / 2;
        line.glyph(left, PLATE_LEFT, PLATE_CAP, PLAIN);
        line.fill(PLATE_MIDDLE, 7, left + PLATE_CAP, right - PLATE_CAP, PLAIN);
        line.glyph(right - PLATE_CAP, PLATE_RIGHT, PLATE_CAP, PLAIN);

        final TextColor stone = stone(view.getRelation());
        line.glyph(left + STONE_INSET, STONE, STONE_WIDTH, stone);
        line.glyph(right - STONE_INSET - STONE_WIDTH, STONE, STONE_WIDTH, stone);
        line.append(-nameWidth / 2, Component.text(view.getTerritory(), TERRITORY).shadowColor(TERRITORY_SHADOW), advance);
    }

    /** The relation's colour, toned down to sit in the iron. */
    static TextColor stone(@Nullable ClanRelation relation) {
        return switch (relation) {
            case null -> TextColor.color(168, 160, 150);
            case SELF, SAFE -> TextColor.color(92, 190, 224);
            case ALLY, ALLY_TRUST -> TextColor.color(104, 196, 96);
            case NEUTRAL -> TextColor.color(236, 196, 72);
            case ENEMY -> TextColor.color(222, 72, 56);
            case PILLAGE -> TextColor.color(206, 96, 214);
        };
    }

    private static void panel(GlyphLine line, List<ClanHudView.Mate> mates) {
        line.glyph(PANEL_X, (char) (PANEL + mates.size() - 1), PANEL_WIDTH, HudAnchor.LEFT.color());
        for (int row = 0; row < mates.size(); row++) {
            final ClanHudView.Mate mate = mates.get(row);
            line.fill((char) (MATE_HEALTH + HEALTH_CODES_PER_ROW * row), 5, NAME_X, NAME_X + mate.getHealth(), HEALTH);

            final Component face = Component.object(ObjectContents.playerHead(mate.getId()))
                    .color(faceColour(FIRST_FACE_DROP + ROW_HEIGHT * row))
                    .shadowColor(ShadowColor.none());
            line.append(FACE_X, face, FACE_WIDTH);

            final String name = shorten(mate.getName());
            line.append(NAME_X, Component.text(name, MATE_NAME)
                    .font(FontCanvas.font("hud_top_name_" + (row + 1)))
                    .shadowColor(MATE_NAME_SHADOW), UtilFont.textWidth(name));
        }
    }

    // A face has no font to give it a height, so its colour tells the pack's text shader how far to move it down: the
    // lowest 5 bits in the high bits of red, the rest in those of green.
    private static TextColor faceColour(int drop) {
        return TextColor.color(HudAnchor.LEFT.mark((drop & 31) << 19 | drop >> 5 << 11));
    }

    private static String shorten(String name) {
        if (UtilFont.textWidth(name) <= NAME_WIDTH) {
            return name;
        }
        int end = name.length();
        while (UtilFont.textWidth(name.substring(0, end) + CUT) > NAME_WIDTH) {
            end--;
        }
        return name.substring(0, end) + CUT;
    }
}
