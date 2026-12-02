package me.mykindos.betterpvp.core.quest;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Quest progress is stored per quest and scope")
class QuestProgressRepositoryTest {

    private static QuestProgressRepository repository;

    @BeforeAll
    static void database() {
        final Database database = TestPostgres.create(null, "quest_progress");
        repository = new QuestProgressRepository(database);
    }

    @Test
    @DisplayName("an active instance comes back with its stages, progress and targets")
    void anActiveInstanceRoundTrips() {
        final ScopeKey scope = solo();
        final QuestInstance instance = instance("wolves", scope);
        instance.getCurrentStages().addAll(Set.of("hunt", "gather"));
        instance.getProgress().put("hunt/kill", 2);
        instance.getTargets().put("hunt/kill", 5);
        instance.getProgress().put("gather/pelt", 0);

        repository.save(instance);
        final QuestInstance loaded = repository.loadActive(List.of(scope)).getFirst();

        assertEquals(instance.getInstanceId(), loaded.getInstanceId());
        assertEquals("wolves", loaded.getQuestId());
        assertEquals(Set.of("hunt", "gather"), loaded.getCurrentStages());
        assertEquals(Map.of("hunt/kill", 2, "gather/pelt", 0), loaded.getProgress());
        assertEquals(Map.of("hunt/kill", 5, "gather/pelt", 1), loaded.getTargets());
    }

    @Test
    @DisplayName("saving again replaces the progress, and a completed instance is listed as completed only")
    void savingAgainReplacesAndCompletionMoves() {
        final ScopeKey scope = solo();
        final QuestInstance instance = instance("once", scope);
        instance.getProgress().put("go/step", 0);
        repository.save(instance);

        instance.getProgress().clear();
        instance.getProgress().put("go/other", 1);
        repository.save(instance);
        assertEquals(Map.of("go/other", 1), repository.loadActive(List.of(scope)).getFirst().getProgress());

        instance.setStatus(QuestInstance.STATUS_COMPLETED);
        repository.save(instance);
        assertTrue(repository.loadActive(List.of(scope)).isEmpty());
        assertEquals(Set.of("solo:" + scope.getId() + ":once"), repository.loadCompletedScopeKeys(List.of(scope)));
    }

    @Test
    @DisplayName("a new instance of the same quest and scope takes over the stored row and its id")
    void aRestartReusesTheStoredRow() {
        final ScopeKey scope = solo();
        final QuestInstance first = instance("daily", scope);
        first.setStatus(QuestInstance.STATUS_COMPLETED);
        repository.save(first);

        final QuestInstance again = instance("daily", scope);
        again.getProgress().put("go/step", 1);
        repository.save(again);

        final QuestInstance loaded = repository.loadActive(List.of(scope)).getFirst();
        assertEquals(first.getInstanceId(), loaded.getInstanceId());
        assertEquals(Map.of("go/step", 1), loaded.getProgress());
        assertTrue(repository.loadCompletedScopeKeys(List.of(scope)).isEmpty());
    }

    @Test
    @DisplayName("only the asked-for scopes are read")
    void onlyTheAskedForScopesAreRead() {
        final ScopeKey mine = solo();
        final ScopeKey clan = new ScopeKey("clan", UUID.randomUUID().toString());
        repository.save(instance("mine", mine));
        repository.save(instance("ours", clan));

        assertEquals(List.of("mine"), repository.loadActive(List.of(mine)).stream()
                .map(QuestInstance::getQuestId).toList());
        assertEquals(Set.of("mine", "ours"), Set.copyOf(repository.loadActive(List.of(mine, clan)).stream()
                .map(QuestInstance::getQuestId).toList()));
        assertTrue(repository.loadActive(List.of(solo())).isEmpty());
    }

    private static ScopeKey solo() {
        return new ScopeKey("solo", UUID.randomUUID().toString());
    }

    private static QuestInstance instance(String questId, ScopeKey scope) {
        return new QuestInstance(UUID.randomUUID(), questId, scope.getType(), scope.getId());
    }
}
