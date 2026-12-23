package me.mykindos.betterpvp.core.menu.dialog.screen;

import me.mykindos.betterpvp.core.utilities.Resources;
import me.mykindos.betterpvp.core.utilities.UtilFont;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Breaks styled text into lines that fit a width. Each line takes the text's own style, so colours set
 * on parts of the text are not kept.
 */
public final class TextWrap {

    private static final String ELLIPSIS = "...";

    private TextWrap() {
    }

    /**
     * @param maxLines the most lines to return, the last one cut with an ellipsis when the text runs on; 0 for no limit
     * @param locale   the language's own rules say where a line may end, since not every script puts spaces between words
     */
    public static List<Component> lines(Component text, int width, int maxLines, Locale locale) {
        final String content = PlainTextComponentSerializer.plainText().serialize(text);
        final BreakIterator breaks = BreakIterator.getLineInstance(locale);
        breaks.setText(content);
        final List<Component> lines = new ArrayList<>();
        int start = 0;
        int end = 0;
        for (int next = breaks.following(0); next != BreakIterator.DONE; next = breaks.next()) {
            final boolean ended = end > start && content.charAt(end - 1) == '\n';
            if (end > start && (ended || !fits(text, content.substring(start, next).strip(), width))) {
                if (maxLines > 0 && lines.size() == maxLines - 1) {
                    lines.add(cut(text, content.substring(start).strip(), width));
                    return lines;
                }
                lines.add(line(text, content.substring(start, end).strip(), width));
                start = end;
            }
            end = next;
        }
        if (start < content.length()) {
            lines.add(line(text, content.substring(start).strip(), width));
        }
        return lines;
    }

    /** One line, cut when a single word is wider than it. */
    private static Component line(Component text, String content, int width) {
        return fits(text, content, width) ? styled(text, content) : cut(text, content, width);
    }

    /** Pixels between wrapped lines: the menu line, or two for the heading size. */
    public static int lineHeight(Component text) {
        return Resources.Font.UI_LARGE.equals(text.font()) ? 18 : 9;
    }

    private static Component cut(Component text, String content, int width) {
        String kept = content;
        while (!kept.isEmpty() && !fits(text, kept + ELLIPSIS, width)) {
            kept = kept.substring(0, kept.length() - 1);
        }
        return styled(text, kept.stripTrailing() + ELLIPSIS);
    }

    private static boolean fits(Component text, String content, int width) {
        return UtilFont.componentWidth(styled(text, content)) - 1 <= width;
    }

    private static Component styled(Component text, String content) {
        return Component.text(content).style(text.style());
    }
}
