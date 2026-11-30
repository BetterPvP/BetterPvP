package me.mykindos.betterpvp.champions.champions.builds.repository;

import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.database.AsyncDSLContext;
import me.mykindos.betterpvp.core.database.Database;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockResult;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static me.mykindos.betterpvp.champions.database.jooq.Tables.CHAMPIONS_BUILDS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A {@link BuildRepository} over a mocked connection: selects return the rows added here, and every other statement
 * is recorded.
 */
final class FakeBuildDatabase {

    static final String CLIENT_UUID = "00000000-0000-0000-0000-000000000007";

    final List<String> statements = new ArrayList<>();
    /** The statements loading made, kept apart from those a test makes afterwards. */
    final List<String> loadStatements = new ArrayList<>();
    final List<Object[]> writes = new ArrayList<>();
    private final DSLContext create = DSL.using(SQLDialect.POSTGRES);
    // In the table's column order, because the select reads champions_builds.* by position
    private final Field<?>[] columns = Stream.concat(Arrays.stream(CHAMPIONS_BUILDS.fields()), Stream.of(CLIENTS.UUID))
            .toArray(Field<?>[]::new);
    private final Result<Record> rows = create.newResult(columns);
    private final Map<String, Skill> skills = new HashMap<>();

    FakeBuildDatabase skill(Skill skill) {
        skills.put(skill.getName(), skill);
        return this;
    }

    /**
     * Adds a build row. Keep it inactive unless a test needs otherwise, since loading an active build with a
     * disabled skill messages the online player.
     */
    FakeBuildDatabase row(String role, int id, boolean active, String sword) {
        final Record row = create.newRecord(columns);
        row.set(CHAMPIONS_BUILDS.CLIENT, 7L);
        row.set(CHAMPIONS_BUILDS.ROLE, role);
        row.set(CHAMPIONS_BUILDS.ID, id);
        row.set(CHAMPIONS_BUILDS.ACTIVE, active ? 1 : 0);
        row.set(CHAMPIONS_BUILDS.SWORD, sword);
        row.set(CLIENTS.UUID, CLIENT_UUID);
        rows.add(row);
        return this;
    }

    GamerBuilds load() {
        final Client client = mock(Client.class);
        when(client.getId()).thenReturn(7L);
        when(client.getUuid()).thenReturn(CLIENT_UUID);
        final GamerBuilds builds = new GamerBuilds(client);
        repository().loadBuilds(builds);
        loadStatements.addAll(statements);
        statements.clear();
        writes.clear();
        return builds;
    }

    @SuppressWarnings("unchecked")
    BuildRepository repository() {
        final DSLContext dsl = DSL.using(new MockConnection(context -> {
            if (context.sql().toLowerCase().startsWith("select")) {
                return new MockResult[]{new MockResult(rows.size(), rows)};
            }
            statements.add(context.sql());
            writes.add(context.bindings());
            return new MockResult[]{new MockResult(1)};
        }), SQLDialect.POSTGRES);
        final AsyncDSLContext async = mock(AsyncDSLContext.class);
        when(async.executeAsyncVoid(any())).thenAnswer(invocation -> {
            ((Consumer<DSLContext>) invocation.getArgument(0)).accept(dsl);
            return CompletableFuture.completedFuture(null);
        });
        final Database database = mock(Database.class);
        when(database.getDslContext()).thenReturn(dsl);
        when(database.getAsyncDslContext()).thenReturn(async);

        final ChampionsSkillManager skillManager = mock(ChampionsSkillManager.class);
        when(skillManager.getObjects()).thenReturn(skills);
        return new BuildRepository(database, skillManager);
    }

}
