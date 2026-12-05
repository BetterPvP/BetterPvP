package me.mykindos.betterpvp.core.utilities;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Stack;

import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.DARK_RED;

public class ComponentWrapper {

    private static final TextComponent UNSUPPORTED = text("ERROR WRAPPING").color(DARK_RED);
    private static final int DEFAULT_LINE_LENGTH = 30;

    /**
     * Sentinel font namespace used to flag a (possibly translatable) component so that it is word-wrapped
     * <i>after</i> being resolved into the viewer's locale. The wrap width is encoded in the font key's value.
     * <p>
     * Wrapping cannot happen when lore is authored, because the text is still an unresolved translatable
     * component (no measurable length) and the viewer's language is unknown. Instead, the line is marked here
     * and the wrapping is deferred to the packet/render boundary where the resolved length is available.
     *
     * @see #markForWrap(Component, int)
     * @see #wrapIfMarked(Component)
     */
    private static final String WRAP_NAMESPACE = "bpvp_wrap";

    /** How far past the wrap width the last word may run, when allowed, rather than sit on a line alone. */
    private static final int MAX_OVERHANG = 6;

    /** Marks where {@link #joinLines(List)} joined two lines, for the wrapper to fill in per language. */
    private static final Key SOFT_JOIN_FONT = Key.key(WRAP_NAMESPACE, "join");
    private static final Component SOFT_JOIN = text(" ").font(SOFT_JOIN_FONT);

    /** Punctuation that must not start a line, in Latin and in full-width (Chinese and Japanese) forms. */
    private static final String CLOSING = ".,;:!?%)]}\u00bb\u203a\u2019\u201d\u2026\u3001\u3002\uff0c\uff0e\uff1a\uff1b\uff01\uff1f\uff09\uff3d\uff5d\u300d\u300f\u3011\u3015\u3009\u300b\u30fc\u3005\u30fb";
    /** Punctuation that must not end a line. */
    private static final String OPENING = "([{\u00ab\u2039\u2018\u201c\uff08\uff3b\uff5b\u300c\u300e\u3010\u3014\u3008\u300a";

    public static List<Component> wrapLine(final Component component) {
        return wrapLine(component, DEFAULT_LINE_LENGTH);
    }

    /**
     * Marks a component so that it is word-wrapped once it has been resolved into a viewer's locale.
     * <p>
     * Use this for translatable lore that must wrap nicely: the actual wrapping is performed later by
     * {@link #wrapIfMarked(Component)} (called at the packet/render boundary), where the resolved, measurable
     * text is available. The marker is carried on the component's font and is stripped before wrapping.
     *
     * @param component the (possibly translatable) component to wrap later
     * @param length    the maximum line length to wrap at
     * @return the component flagged for deferred wrapping
     */
    public static Component markForWrap(final Component component, final int length) {
        return component.font(Key.key(WRAP_NAMESPACE, String.valueOf(length)));
    }

    /**
     * If the (already resolved) component was flagged via {@link #markForWrap(Component, int)}, strips the
     * marker and word-wraps it at the encoded width, returning one component per wrapped line. Otherwise the
     * component is returned unchanged as a single-element list.
     *
     * @param component a resolved component, possibly carrying the wrap marker
     * @return the wrapped lines, or the component itself if it was not marked
     */
    public static List<Component> wrapIfMarked(final Component component) {
        final Key font = component.style().font();
        if (font == null || !WRAP_NAMESPACE.equals(font.namespace())) {
            return Collections.singletonList(component);
        }

        int length = DEFAULT_LINE_LENGTH;
        try {
            length = Integer.parseInt(font.value());
        } catch (NumberFormatException ignored) {
            // fall back to the default width
        }

        final Component stripped = component.style(component.style().toBuilder().font(null).build());
        return wrapLine(stripped, length, true);
    }

    public static List<Component> wrapLine(final Component component, final int length) {
        return wrapLine(component, length, false);
    }

    /**
     * Word-wraps {@code component} into lines of at most {@code length} characters.
     * <p>
     * The text is wrapped as one run, whatever its styling: a word split over differently coloured parts, such as a
     * coloured value followed by a comma or a bracket, stays together. Lines break after whitespace, and between
     * Chinese or Japanese characters, which are written without spaces. A line never starts with closing punctuation
     * ({@code ). , : ;} and the like), even where a space comes before it, as in French. A {@code \n} always breaks.
     *
     * @param component             the component to wrap; anything but a text component is returned as it is
     * @param length                the most characters a line holds; a longer word gets a line of its own
     * @param allowLastWordOverflow whether the last word may run a few characters past {@code length} rather than sit
     *                              on a line alone
     * @return one component per line
     */
    public static List<Component> wrapLine(final Component component, final int length, final boolean allowLastWordOverflow) {
        if (!(component instanceof final TextComponent text)) {
            return Collections.singletonList(component);
        }

        final List<Word> words = words(glyphs(flattenText(text)));
        final List<Component> wrapped = new ArrayList<>();
        final List<Glyph> line = new ArrayList<>();
        int lineLength = 0;

        for (int i = 0; i < words.size(); i++) {
            final Word word = words.get(i);
            if (word.newline()) {
                wrapped.add(build(line));
                line.clear();
                lineLength = 0;
                continue;
            }

            final boolean lastWord = i == words.size() - 1;
            final int end = lineLength + word.visibleLength();
            final boolean overhangs = allowLastWordOverflow && lastWord && end <= length + MAX_OVERHANG;
            if (end > length && lineLength > 0 && !overhangs) {
                wrapped.add(build(line));
                line.clear();
                lineLength = 0;
            }
            line.addAll(word.glyphs());
            lineLength += word.glyphs().size();
        }

        if (!line.isEmpty()) {
            wrapped.add(build(line));
        }
        return wrapped;
    }

    /**
     * Joins lines into one paragraph to be wrapped as a whole, such as a description translated as several lines. Where
     * two lines meet, the wrapper puts a space, or nothing when either side is Chinese or Japanese text, which is
     * written without spaces, so the paragraph reads the same in every language.
     *
     * @param lines the lines, in order
     * @return one component holding every line
     */
    public static Component joinLines(final List<? extends Component> lines) {
        final List<Component> children = new ArrayList<>(lines.size() * 2);
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                children.add(SOFT_JOIN);
            }
            children.add(lines.get(i));
        }
        return text().append(children).build();
    }

    /** One character of the text being wrapped, with its style. */
    private record Glyph(int codePoint, Style style) {
        boolean whitespace() {
            return Character.isWhitespace(codePoint);
        }
    }

    /** A run of glyphs the wrapper never splits, ending after any whitespace that follows it; or a forced break. */
    private record Word(List<Glyph> glyphs, boolean newline) {
        /** The length the word takes on a line, not counting the whitespace after it, which may hang past the end. */
        int visibleLength() {
            int end = glyphs.size();
            while (end > 0 && glyphs.get(end - 1).whitespace()) {
                end--;
            }
            return end;
        }
    }

    /**
     * Every character of {@code parts} in order. A {@link #joinLines soft join} becomes a space, or nothing when the
     * text on either side of it is Chinese or Japanese or is already whitespace.
     */
    private static List<Glyph> glyphs(final List<TextComponent> parts) {
        final List<Glyph> glyphs = new ArrayList<>();
        final List<Integer> softJoins = new ArrayList<>();
        final List<Style> softJoinStyles = new ArrayList<>();
        for (final TextComponent part : parts) {
            final Style style = part.style();
            if (isSoftJoin(style)) {
                softJoins.add(glyphs.size());
                softJoinStyles.add(style.font(null));
                continue;
            }
            part.content().codePoints().forEach(codePoint -> glyphs.add(new Glyph(codePoint, style)));
        }

        // Insert from the back so earlier positions stay valid.
        for (int j = softJoins.size() - 1; j >= 0; j--) {
            final int at = softJoins.get(j);
            final Glyph before = at > 0 ? glyphs.get(at - 1) : null;
            final Glyph after = at < glyphs.size() ? glyphs.get(at) : null;
            if (before == null || after == null || before.whitespace() || after.whitespace()
                    || isCjk(before.codePoint()) || isCjk(after.codePoint())) {
                continue;
            }
            glyphs.add(at, new Glyph(' ', softJoinStyles.get(j)));
        }
        return glyphs;
    }

    private static List<Word> words(final List<Glyph> glyphs) {
        final List<Word> words = new ArrayList<>();
        List<Glyph> current = new ArrayList<>();
        for (int i = 0; i < glyphs.size(); i++) {
            final Glyph glyph = glyphs.get(i);
            if (glyph.codePoint() == '\n') {
                if (!current.isEmpty()) {
                    words.add(new Word(current, false));
                    current = new ArrayList<>();
                }
                words.add(new Word(List.of(), true));
                continue;
            }
            if (!current.isEmpty() && canBreakBefore(glyphs, i)) {
                words.add(new Word(current, false));
                current = new ArrayList<>();
            }
            current.add(glyph);
        }
        if (!current.isEmpty()) {
            words.add(new Word(current, false));
        }
        return words;
    }

    /** Whether a line may start at {@code glyphs[index]}. */
    private static boolean canBreakBefore(final List<Glyph> glyphs, final int index) {
        final Glyph glyph = glyphs.get(index);
        final Glyph previous = glyphs.get(index - 1);
        if (glyph.whitespace() || isClosing(glyph.codePoint())) {
            return false;
        }
        if (previous.whitespace()) {
            // Not after an opening bracket or quote followed by a space, as in French "\u00ab text \u00bb".
            int before = index - 1;
            while (before >= 0 && glyphs.get(before).whitespace()) {
                before--;
            }
            return before < 0 || !isOpening(glyphs.get(before).codePoint());
        }
        return (isCjk(previous.codePoint()) || isCjk(glyph.codePoint())) && !isOpening(previous.codePoint());
    }

    /** Punctuation that must not start a line. */
    private static boolean isClosing(final int codePoint) {
        return CLOSING.indexOf(codePoint) >= 0;
    }

    /** Punctuation that must not end a line. */
    private static boolean isOpening(final int codePoint) {
        return OPENING.indexOf(codePoint) >= 0;
    }

    /** Chinese and Japanese characters and punctuation, which are written without spaces between words. */
    private static boolean isCjk(final int codePoint) {
        final Character.UnicodeScript script = Character.UnicodeScript.of(codePoint);
        if (script == Character.UnicodeScript.HAN || script == Character.UnicodeScript.HIRAGANA
                || script == Character.UnicodeScript.KATAKANA) {
            return true;
        }
        final Character.UnicodeBlock block = Character.UnicodeBlock.of(codePoint);
        return block == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
                || block == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS;
    }

    private static boolean isSoftJoin(final Style style) {
        return SOFT_JOIN_FONT.equals(style.font());
    }

    /** One line from its glyphs, with neighbouring glyphs of the same style merged into one text component. */
    private static Component build(final List<Glyph> glyphs) {
        final TextComponent.Builder line = text();
        final StringBuilder run = new StringBuilder();
        Style runStyle = null;
        for (final Glyph glyph : glyphs) {
            if (runStyle != null && !runStyle.equals(glyph.style())) {
                line.append(text(run.toString()).style(runStyle));
                run.setLength(0);
            }
            runStyle = glyph.style();
            run.appendCodePoint(glyph.codePoint());
        }
        if (runStyle != null) {
            line.append(text(run.toString()).style(runStyle));
        }
        return line.build();
    }

    private static List<TextComponent> flattenText(final TextComponent component) {
        final List<TextComponent> flattened = new ArrayList<>();
        final Style style = component.style();
        final Style enforcedState = enforceStyleStates(style);
        final TextComponent first = component.style(enforcedState);

        final Stack<TextComponent> toCheck = new Stack<>();
        toCheck.add(first);

        while (!toCheck.empty()) {

            final TextComponent parent = toCheck.pop();
            final String content = parent.content();
            if (!content.isEmpty()) {
                flattened.add(parent);
            }

            final List<Component> children = parent.children();
            final List<Component> reversed = children.reversed();
            for (final Component child : reversed) {
                if (child instanceof final TextComponent text) {
                    final Style parentStyle = parent.style();
                    final Style textStyle = text.style();
                    final Style merge = parentStyle.merge(textStyle);
                    final TextComponent childComponent = text.style(merge);
                    toCheck.add(childComponent);
                } else {
                    toCheck.add(UNSUPPORTED);
                }
            }
        }
        return flattened;
    }

    private static Style enforceStyleStates(final Style style) {
        final Style.Builder builder = style.toBuilder();
        final Map<TextDecoration, TextDecoration.State> map = style.decorations();
        map.forEach((decoration, state) -> {
            if (state == TextDecoration.State.NOT_SET) {
                builder.decoration(decoration, false);
            }
        });
        return builder.build();
    }

}
