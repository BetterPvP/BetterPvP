package me.mykindos.betterpvp.champions.champions.builds.repository;

import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.components.champions.SkillType;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("A skill disabled while its build loads survives the build's next save")
class BuildRepositoryTest {

    private final List<Object[]> writes = new ArrayList<>();
    private final Skill disabled = skill("Disabled", SkillType.SWORD, false);
    private final Skill enabled = skill("Enabled", SkillType.SWORD, true);
    private Result<Record> rows = DSL.using(SQLDialect.POSTGRES).newResult();

    @Test
    @DisplayName("the disabled skill is written back unchanged")
    void aDisabledSkillIsWrittenBackUnchanged() {
        final RoleBuild build = loadBuildWithSword("Disabled,3");

        repository().update(build);

        assertEquals(1, writes.size());
        assertTrue(Arrays.asList(writes.getFirst()).contains("Disabled,3"), Arrays.toString(writes.getFirst()));
    }

    @Test
    @DisplayName("the disabled skill keeps its points")
    void aDisabledSkillKeepsItsPoints() {
        final RoleBuild build = loadBuildWithSword("Disabled,3");

        assertEquals(RoleBuild.MAX_POINTS - 3, build.getPoints());
    }

    @Test
    @DisplayName("choosing another skill for the slot replaces it")
    void choosingAnotherSkillForTheSlotReplacesTheDisabledOne() {
        final RoleBuild build = loadBuildWithSword("Disabled,3");

        build.setSkill(SkillType.SWORD, enabled, 1);
        repository().update(build);

        assertEquals(RoleBuild.MAX_POINTS, build.getPoints());
        assertTrue(Arrays.asList(writes.getFirst()).contains("Enabled,1"), Arrays.toString(writes.getFirst()));
        assertTrue(Arrays.stream(writes.getFirst()).noneMatch("Disabled,3"::equals),
                Arrays.toString(writes.getFirst()));
    }

    private RoleBuild loadBuildWithSword(String sword) {
        final DSLContext create = DSL.using(SQLDialect.POSTGRES);
        // In the table's column order, because the select reads champions_builds.* by position
        final Field<?>[] columns = Stream.concat(Arrays.stream(CHAMPIONS_BUILDS.fields()), Stream.of(CLIENTS.UUID))
                .toArray(Field<?>[]::new);
        final Record row = create.newRecord(columns);
        row.set(CHAMPIONS_BUILDS.CLIENT, 7L);
        row.set(CHAMPIONS_BUILDS.ROLE, "Knight");
        row.set(CHAMPIONS_BUILDS.ID, 1);
        // Inactive, so loading does not message an online player
        row.set(CHAMPIONS_BUILDS.ACTIVE, 0);
        row.set(CHAMPIONS_BUILDS.SWORD, sword);
        row.set(CLIENTS.UUID, "00000000-0000-0000-0000-000000000007");
        rows = create.newResult(row.fields());
        rows.add(row);

        final Client client = mock(Client.class);
        when(client.getId()).thenReturn(7L);
        when(client.getUuid()).thenReturn("00000000-0000-0000-0000-000000000007");
        final GamerBuilds builds = new GamerBuilds(client);
        repository().loadBuilds(builds);
        assertEquals(1, builds.getBuilds().size());
        writes.clear();
        return builds.getBuilds().getFirst();
    }

    @SuppressWarnings("unchecked")
    private BuildRepository repository() {
        final DSLContext dsl = DSL.using(new MockConnection(context -> {
            if (context.sql().toLowerCase().startsWith("select")) {
                return new MockResult[]{new MockResult(rows.size(), rows)};
            }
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

        final Map<String, Skill> skills = new HashMap<>(Map.of(disabled.getName(), disabled,
                enabled.getName(), enabled));
        final ChampionsSkillManager skillManager = mock(ChampionsSkillManager.class);
        when(skillManager.getObjects()).thenReturn(skills);
        return new BuildRepository(database, skillManager);
    }

    private static Skill skill(String name, SkillType type, boolean isEnabled) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(type);
        when(skill.isEnabled()).thenReturn(isEnabled);
        when(skill.getMaxLevel()).thenReturn(5);
        return skill;
    }
}
