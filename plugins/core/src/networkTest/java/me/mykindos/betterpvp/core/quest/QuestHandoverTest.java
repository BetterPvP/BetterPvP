package me.mykindos.betterpvp.core.quest;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.network.Network;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("A quest advanced on one server")
class QuestHandoverTest {

    private static Network network;
    private static QuestProgressRepository camp;
    private static QuestProgressRepository spawn;

    @BeforeAll
    static void start() throws Exception {
        MockBukkit.mock();
        network = new Network();
        final DSLContext ctx = DSL.using(network.getDataSource(), SQLDialect.POSTGRES);
        ctx.execute("""
                CREATE TABLE quest_instances (
                    id uuid PRIMARY KEY DEFAULT gen_random_uuid(), quest_id text NOT NULL, scope_type text NOT NULL,
                    scope_id text NOT NULL, status text NOT NULL DEFAULT 'active',
                    current_stages jsonb NOT NULL DEFAULT '[]'::jsonb, UNIQUE (quest_id, scope_type, scope_id))""");
        ctx.execute("""
                CREATE TABLE quest_objective_progress (
                    instance_id uuid NOT NULL REFERENCES quest_instances(id) ON DELETE CASCADE,
                    objective_key text NOT NULL, progress integer NOT NULL DEFAULT 0,
                    target integer NOT NULL DEFAULT 1, PRIMARY KEY (instance_id, objective_key))""");
        camp = new QuestProgressRepository(database(ctx));
        spawn = new QuestProgressRepository(database(ctx));
    }

    @AfterAll
    static void stop() throws Exception {
        if (network != null) {
            network.close();
        }
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("shows on the next server the player joins, and only the player's own scopes are read")
    void nextServerReadsTheAdvancedQuest() {
        final UUID player = UUID.randomUUID();
        final ScopeKey solo = new ScopeKey("solo", player.toString());
        final QuestInstance started = new QuestInstance(UUID.randomUUID(), "first_blood", "solo", player.toString());
        started.getCurrentStages().add("hunt");
        started.getProgress().put("hunt:kills", 1);
        started.getTargets().put("hunt:kills", 5);
        spawn.save(started);
        spawn.save(new QuestInstance(UUID.randomUUID(), "first_blood", "solo", UUID.randomUUID().toString()));

        final QuestInstance onCamp = camp.loadActive(List.of(solo)).getFirst();
        onCamp.getProgress().put("hunt:kills", 4);
        camp.save(onCamp);
        final QuestInstance finished = new QuestInstance(UUID.randomUUID(), "tutorial", "solo", player.toString());
        finished.setStatus(QuestInstance.STATUS_COMPLETED);
        camp.save(finished);

        final List<QuestInstance> onSpawn = spawn.loadActive(List.of(solo, new ScopeKey("server", "global")));
        assertEquals(1, onSpawn.size(), "another player's quest was read");
        assertEquals(4, onSpawn.getFirst().getProgress().get("hunt:kills"));
        assertEquals(Set.of("hunt"), onSpawn.getFirst().getCurrentStages());
        assertEquals(Set.of("solo:" + player + ":tutorial"), spawn.loadCompletedScopeKeys(List.of(solo)));
    }

    private static Database database(DSLContext ctx) {
        final Database database = mock(Database.class);
        when(database.getDslContext()).thenReturn(ctx);
        return database;
    }
}
