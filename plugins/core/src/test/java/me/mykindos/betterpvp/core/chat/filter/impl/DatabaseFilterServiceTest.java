package me.mykindos.betterpvp.core.chat.filter.impl;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The chat filter reads its words from the database: a message with one of them, written plainly or disguised, is
 * caught and starred out, words can be added and removed, and with no words at all nothing is touched.
 */
class DatabaseFilterServiceTest {

    private static Database database;
    private DatabaseFilterService filter;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "chat_filter");
    }

    @BeforeEach
    void setUp() {
        database.getDslContext().execute("DELETE FROM chat_filter");
        database.getDslContext().execute("INSERT INTO chat_filter (word, created_at) VALUES ('darn', 0)");
        // A disabled plugin runs the reload timer's first pass inline, so the words load here
        filter = new DatabaseFilterService(mock(Core.class), database);
    }

    @Test
    void aMessageWithAFilteredWordIsCaughtAndStarredOut() {
        assertEquals(Set.of("darn"), filter.getFilteredWords());
        assertTrue(filter.isFiltered("well DARN it").join());
        assertEquals("well **** it", filter.filterMessage("well DARN it").join());
    }

    @Test
    void aDisguisedWordIsCaughtToo() {
        assertTrue(filter.isFiltered("d4rn").join());
        assertFalse(filter.filterMessage("d4rn").join().contains("4"));
    }

    @Test
    void aCleanMessageIsLeftAlone() {
        assertFalse(filter.isFiltered("good game").join());
        assertEquals("good game", filter.filterMessage("good game").join());
    }

    @Test
    void aComponentKeepsItsStyleWhenStarredOut() {
        final Component message = Component.text("darn", NamedTextColor.RED);

        final Component filtered = filter.filterMessage(message).join();

        assertEquals("****", ((TextComponent) filtered).content());
        assertEquals(NamedTextColor.RED, filtered.color());
        final Component clean = Component.text("fine");
        assertSame(clean, filter.filterMessage(clean).join());
        final Component notText = Component.translatable("some.key");
        assertSame(notText, filter.filterMessage(notText).join());
    }

    @Test
    void addingAWordFiltersItAndAddingItTwiceDoesNothing() {
        assertTrue(filter.addFilteredWord("  Heck ").join());
        assertFalse(filter.addFilteredWord("heck").join());
        assertFalse(filter.addFilteredWord(" ").join());

        assertTrue(filter.isFiltered("oh heck").join());
        assertEquals(Set.of("darn", "heck"), filter.getFilteredWords());
    }

    @Test
    void removingTheLastWordFiltersNothing() {
        assertFalse(filter.removeFilteredWord("never-added").join());
        assertFalse(filter.removeFilteredWord(null).join());

        assertTrue(filter.removeFilteredWord("DARN").join());

        assertFalse(filter.isFiltered("darn").join());
        assertEquals("darn", filter.filterMessage("darn").join());
        assertTrue(filter.getFilteredWords().isEmpty());
    }

    @Test
    void theDefaultFilterLetsEverythingThrough() {
        final DefaultFilterService none = new DefaultFilterService();
        final Component message = Component.text("darn");

        assertFalse(none.isFiltered("darn").join());
        assertEquals("darn", none.filterMessage("darn").join());
        assertSame(message, none.filterMessage(message).join());
        assertFalse(none.addFilteredWord("darn").join());
        assertFalse(none.removeFilteredWord("darn").join());
        assertTrue(none.getFilteredWords().isEmpty());
    }
}
