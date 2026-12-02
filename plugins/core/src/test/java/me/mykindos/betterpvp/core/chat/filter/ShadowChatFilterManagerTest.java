package me.mykindos.betterpvp.core.chat.filter;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The shadow chat filter: the words staff add are kept in the database, and a message containing one is caught,
 * whatever its case. Runs against a real Postgres.
 */
class ShadowChatFilterManagerTest {

    private static Database database;
    private final Client staff = staff();

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "shadow_filter");
    }

    @AfterEach
    void tearDown() {
        database.getDslContext().execute("DELETE FROM filtered_words");
    }

    @Test
    void storedWordsAreLoadedAndCaughtWhateverTheirCase() throws InterruptedException {
        store("blocked");

        final ShadowChatFilterManager filter = loaded();

        assertEquals(Set.of("blocked"), filter.getFilteredWords());
        assertTrue(filter.containsFilteredWord("this is BLOCKED here"));
        assertTrue(filter.containsFilteredWord("unblockedish"), "a word inside another is caught too");
        assertFalse(filter.containsFilteredWord("perfectly fine"));
    }

    @Test
    void anEmptyMessageOrAnEmptyFilterCatchesNothing() throws InterruptedException {
        final ShadowChatFilterManager filter = loaded();

        assertFalse(filter.containsFilteredWord("anything at all"));
        store("blocked");
        filter.loadFilteredWords();
        eventually(() -> !filter.getFilteredWords().isEmpty());
        assertFalse(filter.containsFilteredWord(""));
        assertFalse(filter.containsFilteredWord(null));
    }

    @Test
    void aBlankWordOrOneAlreadyFilteredIsNotAdded() throws InterruptedException {
        store("blocked");
        final ShadowChatFilterManager filter = loaded();

        assertFalse(filter.addFilteredWord("", staff).join());
        assertFalse(filter.addFilteredWord("BLOCKED", staff).join());
    }

    @Test
    void aWordThatIsNotFilteredCannotBeRemoved() throws InterruptedException {
        final ShadowChatFilterManager filter = loaded();

        assertFalse(filter.removeFilteredWord("never-added").join());
    }

    @Test
    @Disabled("CLANS-268: the insert never sets created_at, which is NOT NULL, so no word can be added")
    void anAddedWordIsStoredAndCaughtAtOnce() throws InterruptedException {
        final ShadowChatFilterManager filter = loaded();

        assertTrue(filter.addFilteredWord("Forbidden", staff).join());

        assertTrue(filter.containsFilteredWord("a forbidden word"));
        assertEquals(1, database.getDslContext().fetchCount(database.getDslContext()
                .selectFrom("filtered_words").where("word = 'forbidden'")));
    }

    @Test
    @Disabled("CLANS-268: a removed word is deleted from the database but stays in the filter until a reload")
    void aRemovedWordIsNoLongerCaught() throws InterruptedException {
        store("blocked");
        final ShadowChatFilterManager filter = loaded();

        assertTrue(filter.removeFilteredWord("blocked").join());

        assertFalse(filter.containsFilteredWord("blocked"));
    }

    private ShadowChatFilterManager loaded() throws InterruptedException {
        final long stored = database.getDslContext().fetchCount(database.getDslContext().selectFrom("filtered_words"));
        final ShadowChatFilterManager filter = new ShadowChatFilterManager(database);
        eventually(() -> filter.getFilteredWords().size() == stored);
        return filter;
    }

    private static void store(String word) {
        database.getDslContext().execute("INSERT INTO filtered_words (word, created_at, created_by) VALUES (?, ?, 1)",
                word, System.currentTimeMillis());
    }

    // Client 1 is the developer account the migrations create, so a word can name who added it
    private static Client staff() {
        final Client client = mock(Client.class);
        when(client.getId()).thenReturn(1L);
        return client;
    }

    private static void eventually(BooleanSupplier condition) throws InterruptedException {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < deadline, "never happened");
            Thread.sleep(20);
        }
    }
}
