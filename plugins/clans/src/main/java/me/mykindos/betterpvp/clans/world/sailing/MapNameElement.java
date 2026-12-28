package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.core.menu.dialog.CanvasElement;
import me.mykindos.betterpvp.core.menu.dialog.DialogClick;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionSpec;
import me.mykindos.betterpvp.core.menu.dialog.screen.ElementType;
import me.mykindos.betterpvp.core.menu.dialog.screen.Node;
import me.mykindos.betterpvp.core.menu.dialog.screen.RenderContext;
import me.mykindos.betterpvp.core.menu.dialog.screen.TextSpec;
import me.mykindos.betterpvp.core.utilities.Resources;
import me.mykindos.betterpvp.core.utilities.UtilFont;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code clans:map_name}: a place's name in the map's own lettering, spaced out and in capitals. Properties:
 * <ul>
 *   <li>{@code place}: the place's id, which also names its translation and where a click sails</li>
 *   <li>{@code lettering}: {@code painted}, {@code painted_large}, {@code chart} or {@code chart_large}</li>
 *   <li>{@code lines}: the {@code [middle, top]} of each line. A name of several words puts one on each line, and the
 *   last line takes what is left</li>
 *   <li>{@code left}, {@code right}: how far the name may reach. A longer one moves sideways, then its letters close
 *   up</li>
 * </ul>
 */
class MapNameElement implements ElementType {

    private static final int LINE = 9;

    /** The pixels a letter's glow adds to its advance: 3 before it, 4 after it and the one the client adds. */
    private static final int GLOW = 8;
    private static final int GLOW_BEFORE = 3;
    private static final int GLOW_AFTER = 4;
    /** What a space adds to the gap between two letters. */
    private static final int SPACE = 4;

    private static final Map<String, Lettering> LETTERINGS = Map.of(
            "painted", new Lettering("painted", "painted", 1, 0, TextColor.color(0xF6ECD2)),
            "painted_large", new Lettering("painted_large", "painted_large", 5, 0, TextColor.color(0xF6ECD2)),
            "chart", new Lettering("chart", "chart_large", 3, 1, TextColor.color(0xFFFFFF)),
            "chart_large", new Lettering("chart_large", "chart_capital", 5, 1, TextColor.color(0xFFFFFF)));

    /** Whether the lettering has every letter of a name. It is Latin only. */
    static boolean covers(@NotNull String name) {
        return name.codePoints().filter(Character::isLetter)
                .allMatch(letter -> Character.UnicodeScript.of(letter) == Character.UnicodeScript.LATIN);
    }

    @Override
    public List<String> validate(Node.Custom node) {
        final Map<String, Object> properties = node.getProperties();
        if (!LETTERINGS.containsKey(String.valueOf(properties.get("lettering")))) {
            return List.of("has no lettering " + properties.get("lettering"));
        }
        if (!(properties.get("place") instanceof String) || !(properties.get("lines") instanceof List<?> lines) || lines.isEmpty()) {
            return List.of("needs a place and its lines");
        }
        return List.of();
    }

    @Override
    public void render(Node.Custom node, RenderContext context) {
        final Map<String, Object> properties = node.getProperties();
        final Lettering lettering = LETTERINGS.get((String) properties.get("lettering"));
        final String place = (String) properties.get("place");
        final List<?> lines = (List<?>) properties.get("lines");
        final int left = number(properties.get("left"));
        final int right = number(properties.get("right"));
        final String name = PlainTextComponentSerializer.plainText()
                .serialize(context.text(TextSpec.key("clans.map." + place + ".name")))
                // Not in the player's own locale, as a Turkish capital i is a letter the fonts lack
                .toUpperCase(Locale.ROOT);
        final Component tip = context.text(TextSpec.of("{tips." + place + "}"));
        final DialogClick click = context.click(new ActionSpec.Call("sail", Map.of("place", place)));

        final String[] words = name.split(" ", lines.size());
        for (int index = 0; index < words.length; index++) {
            final List<?> line = (List<?>) lines.get(index);
            int gap = lettering.gap;
            while (gap > lettering.smallestGap && lettering.width(words[index], gap) > right - left) {
                gap--;
            }
            final int width = lettering.width(words[index], gap);
            final int x = Math.max(left, Math.min(number(line.getFirst()) - width / 2, right - width));
            final CanvasElement placed = context.getCanvas().place(context.getOriginX() + x - GLOW_BEFORE,
                    context.getOriginY() + number(line.get(1)), lettering.write(words[index], gap),
                    width + GLOW_BEFORE + GLOW_AFTER + 1, LINE);
            placed.tooltip(tip).onClick(click);
        }
    }

    private static int number(Object value) {
        return ((Number) value).intValue();
    }

    /** A font of the pack for a word's first letter and one for the rest, both on the same baseline. */
    private static final class Lettering {

        private final Key font;
        private final Key capital;
        /** Pixels between two letters when there is room. */
        private final int gap;
        private final int smallestGap;
        private final TextColor colour;

        private Lettering(String font, String capital, int gap, int smallestGap, TextColor colour) {
            this.font = Key.key("betterpvp", "map/" + font);
            this.capital = Key.key("betterpvp", "map/" + capital);
            this.gap = gap;
            this.smallestGap = smallestGap;
            this.colour = colour;
        }

        private Key font(int index) {
            return index == 0 ? capital : font;
        }

        /** The width of a word's letters, from the first one's left edge to the last one's right edge. */
        private int width(String word, int gap) {
            return UtilFont.componentWidth(write(word, gap)) - GLOW;
        }

        private Component write(String word, int gap) {
            final TextComponent.Builder text = Component.text().color(colour).shadowColor(ShadowColor.none());
            for (int index = 0; index < word.length(); index++) {
                if (word.charAt(index) == ' ') {
                    text.append(advance(SPACE));
                    continue;
                }
                if (index > 0) {
                    text.append(advance(gap - GLOW));
                }
                text.append(Component.text(word.charAt(index)).font(font(index)));
            }
            return text.build();
        }

        private static Component advance(int pixels) {
            return Component.translatable("space." + pixels).font(Resources.Font.SPACE);
        }
    }
}
