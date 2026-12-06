package me.mykindos.betterpvp.progression.booster;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/**
 * CLANS-320: a booster is saved under the client's whole id. It used to keep only the low 32 bits, so two players whose
 * ids shared them shared a booster.
 */
class BoosterRepositoryTest {

    /** Two client ids with the same low 32 bits. */
    private static final long FIRST = (1L << 32) + 5;
    private static final long SECOND = (2L << 32) + 5;

    private static Database database;
    private static DSLContext sql;
    private static BoosterRepository repository;

    @BeforeAll
    static void migrate() {
        database = TestPostgres.create("classpath:progression-migrations/postgres/", "progression");
        sql = database.getDslContext();
        repository = new BoosterRepository(database, mock(ClientManager.class));
        for (long id : new long[]{FIRST, SECOND}) {
            sql.execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", id, uuid(id).toString(), "Player" + (id >>> 32));
        }
    }

    @AfterAll
    static void close() {
        TestPostgres.close(database);
    }

    @Test
    @DisplayName("A booster belongs only to the player who has it, and goes when they are deleted")
    void boosterIsKeptUnderTheWholeId() {
        repository.saveBooster(uuid(FIRST), 1_000L);

        assertEquals(Optional.of(1_000L), repository.getBoosterExpiry(uuid(FIRST)).join());
        assertEquals(Optional.empty(), repository.getBoosterExpiry(uuid(SECOND)).join());

        sql.execute("DELETE FROM clients WHERE id = ?", FIRST);
        assertEquals(0, sql.fetchCount(sql.selectFrom("progression_boosters")));
    }

    private static UUID uuid(long id) {
        return new UUID(0, id);
    }
}
