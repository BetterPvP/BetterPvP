package me.mykindos.betterpvp.core.utilities;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("ComponentWrapper word wrapping")
class ComponentWrapperTest {

    private static List<String> wrap(Component component, int length) {
        return ComponentWrapper.wrapLine(component, length).stream()
                .map(line -> PlainTextComponentSerializer.plainText().serialize(line).stripTrailing())
                .toList();
    }

    @Test
    @DisplayName("a word split over differently coloured parts moves to the next line whole")
    void wordAcrossStylesStaysTogether() {
        final Component line = Component.text("Affects Whirlwind Sword (")
                .append(Component.text("Brute", NamedTextColor.WHITE))
                .append(Component.text(")."));
        assertEquals(List.of("Affects Whirlwind Sword", "(Brute)."), wrap(line, 30));
    }

    @Test
    @DisplayName("a coloured value keeps the punctuation after it and the line carries on past it")
    void colouredValueDoesNotBreakTheLine() {
        final Component line = Component.text("every ")
                .append(Component.text("0.5s", NamedTextColor.GREEN))
                .append(Component.text(", dealing "))
                .append(Component.text("40%", NamedTextColor.GREEN))
                .append(Component.text(" damage."));
        assertEquals(List.of("every 0.5s, dealing 40% damage."), wrap(line, 40));
        assertEquals(List.of("every 0.5s, dealing", "40% damage."), wrap(line, 20));
    }

    @Test
    @DisplayName("a line never starts with punctuation, even after a space as in French")
    void noPunctuationAtLineStart() {
        assertEquals(List.of("Dégâts infligés aux ennemis :", "40%"),
                wrap(Component.text("Dégâts infligés aux ennemis : 40%"), 29));
    }

    @Test
    @DisplayName("a word that fits exactly is not pushed down by its trailing space")
    void trailingSpaceDoesNotCount() {
        assertEquals(List.of("aaaa bbbb", "cccc"), wrap(Component.text("aaaa bbbb cccc"), 9));
    }

    @Test
    @DisplayName("Chinese text wraps between characters, never before closing punctuation")
    void cjkWrapsBetweenCharacters() {
        final List<String> lines = wrap(Component.text("旋风剑变为引导技能，将敌人拉近。"), 5);
        assertEquals("旋风剑变为引导技能，将敌人拉近。", String.join("", lines));
        lines.forEach(line -> assertEquals(false, line.startsWith("，") || line.startsWith("。"), lines.toString()));
        lines.forEach(line -> assertEquals(true, line.length() <= 6, lines.toString()));
    }

    @Test
    @DisplayName("the last word may overhang the width by a few characters, but no more")
    void lastWordOverhang() {
        assertEquals(List.of("Affects Whirlwind Sword (Brute)."),
                ComponentWrapper.wrapLine(Component.text("Affects Whirlwind Sword (Brute)."), 30, true).stream()
                        .map(PlainTextComponentSerializer.plainText()::serialize).toList());
        assertEquals(List.of("You are slowed while ", "channelling."),
                ComponentWrapper.wrapLine(Component.text("You are slowed while channelling."), 22, true).stream()
                        .map(PlainTextComponentSerializer.plainText()::serialize).toList());
    }

    @Test
    @DisplayName("a newline always breaks")
    void newlineBreaks() {
        assertEquals(List.of("one", "two"), wrap(Component.text("one\ntwo"), 30));
    }

    @Test
    @DisplayName("joined lines read as one paragraph: a space between words, none between Chinese characters")
    void joinLines() {
        assertEquals(List.of("first line second line"), wrap(ComponentWrapper.joinLines(List.of(
                Component.text("first line"), Component.text("second line"))), 40));
        assertEquals(List.of("将敌人拉近，造成伤害。"), wrap(ComponentWrapper.joinLines(List.of(
                Component.text("将敌人拉近，"), Component.text("造成伤害。"))), 40));
    }

    @Test
    @DisplayName("a marked, joined paragraph wraps across the join")
    void markedParagraphWrapsAcrossJoin() {
        final Component paragraph = ComponentWrapper.markForWrap(ComponentWrapper.joinLines(List.of(
                Component.text("pulls enemies in every 0.5s,"), Component.text("dealing 40% damage."))), 30);
        final List<String> lines = ComponentWrapper.wrapIfMarked(paragraph).stream()
                .map(line -> PlainTextComponentSerializer.plainText().serialize(line).stripTrailing())
                .toList();
        assertEquals(List.of("pulls enemies in every 0.5s,", "dealing 40% damage."), lines);
    }
}
