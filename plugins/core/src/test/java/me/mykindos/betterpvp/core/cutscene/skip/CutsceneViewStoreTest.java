package me.mykindos.betterpvp.core.cutscene.skip;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which cutscenes each player has seen, kept in Postgres so a first viewing stays a first viewing across restarts. */
class CutsceneViewStoreTest {

    private static Database database;
    private PlayerMock player;
    private CutsceneViewStore store;

    @BeforeAll
    static void startDatabase() {
        database = TestPostgres.create(null, "cutscene_views_test");
    }

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
        store = new CutsceneViewStore(database);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aRecordedViewIsSeenAtOnceWhateverTheCase() {
        assertFalse(store.hasSeen(player.getUniqueId(), "tour"));

        store.record(player, "Tour");

        assertTrue(store.hasSeen(player.getUniqueId(), "TOUR"));
        assertEquals(Set.of("tour"), store.seenBy(player.getUniqueId()));
    }

    @Test
    void viewsSurviveARestartAndRepeatsAreCounted() {
        store.record(player, "tour");
        store.record(player, "tour");
        store.record(player, "Intro");

        final CutsceneViewStore restarted = new CutsceneViewStore(database);
        assertFalse(restarted.hasSeen(player.getUniqueId(), "tour"), "nothing is known until the player is loaded");
        restarted.load(player.getUniqueId()).join();

        assertEquals(Set.of("tour", "intro"), restarted.seenBy(player.getUniqueId()));
        assertEquals(2, times(player.getUniqueId(), "tour"));
        assertEquals(1, times(player.getUniqueId(), "Intro"));
    }

    @Test
    void forgettingAViewMakesTheNextOneAFirstViewingAgain() {
        store.record(player, "tour");

        store.forget(player.getUniqueId(), "tour");
        store.forget(UUID.randomUUID(), "tour");

        assertFalse(store.hasSeen(player.getUniqueId(), "tour"));
        final CutsceneViewStore restarted = new CutsceneViewStore(database);
        restarted.load(player.getUniqueId()).join();
        assertFalse(restarted.hasSeen(player.getUniqueId(), "tour"));
    }

    @Test
    void unloadingDropsOnlyTheCachedViews() {
        store.record(player, "tour");

        store.unload(player.getUniqueId());

        assertTrue(store.seenBy(player.getUniqueId()).isEmpty());
        store.load(player.getUniqueId()).join();
        assertTrue(store.hasSeen(player.getUniqueId(), "tour"));
    }

    private static int times(UUID viewer, String cutscene) {
        return database.getAsyncDslContext().executeAsync(context -> context
                .select(DSL.field(DSL.name("times"), Integer.class))
                .from(DSL.table(DSL.name("cutscene_views")))
                .where(DSL.field(DSL.name("viewer"), UUID.class).eq(viewer))
                .and(DSL.field(DSL.name("cutscene"), String.class).eq(cutscene))
                .fetchOne(0, Integer.class)).join();
    }
}
