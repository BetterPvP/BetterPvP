package me.mykindos.betterpvp.champions.champions.builds.repository;

import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.core.components.champions.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Each role keeps exactly one active build")
class ActiveBuildRepositoryTest {

    private final FakeBuildDatabase database = new FakeBuildDatabase();

    @Test
    @DisplayName("switching the active build is one statement")
    void switchingTheActiveBuildIsOneStatement() {
        final GamerBuilds builds = database.row("Knight", 1, true, null).row("Knight", 2, false, null).load();

        database.repository().activate(builds.getBuild(Role.KNIGHT, 2).orElseThrow());

        assertEquals(1, database.statements.size(), database.statements::toString);
        final String sql = database.statements.getFirst().toLowerCase(Locale.ROOT);
        assertTrue(sql.startsWith("update") && sql.contains("\"active\" = case"), sql);
    }

    @Test
    @DisplayName("saving a build leaves which one is active alone")
    void savingABuildLeavesWhichOneIsActiveAlone() {
        final GamerBuilds builds = database.row("Knight", 1, true, null).load();

        database.repository().update(builds.getBuild(Role.KNIGHT, 1).orElseThrow());

        final String sql = database.statements.getFirst().toLowerCase(Locale.ROOT);
        assertFalse(sql.substring(sql.indexOf("do update")).contains("\"active\""), sql);
    }

    @Test
    @DisplayName("a second active row for a role loads inactive")
    void aSecondActiveRowForARoleLoadsInactive() {
        final GamerBuilds builds = database.row("Knight", 1, true, null).row("Knight", 2, true, null).load();

        final RoleBuild first = builds.getBuild(Role.KNIGHT, 1).orElseThrow();
        assertSame(first, builds.getActiveBuild(Role.KNIGHT));
        assertFalse(builds.getBuild(Role.KNIGHT, 2).orElseThrow().isActive());
        // And the database is put right
        assertEquals(1, database.loadStatements.size(), database.loadStatements::toString);
        assertTrue(database.loadStatements.getFirst().toLowerCase(Locale.ROOT).startsWith("update"));
    }

    @Test
    @DisplayName("a role the player has no builds for gets a starter build and three empty ones")
    void aRoleThePlayerHasNoBuildsForGetsItsDefaultBuilds() {
        final GamerBuilds builds = database.row("Knight", 2, true, null).load();

        database.repository().loadDefaultBuilds(builds);

        for (Role role : Role.values()) {
            final long count = builds.getBuilds().stream().filter(build -> build.getRole() == role).count();
            assertEquals(role == Role.KNIGHT ? 1 : 4, count, role::name);
            assertEquals(role == Role.KNIGHT ? 2 : 1, builds.getActiveBuild(role).getId(), role::name);
            for (int id = 2; role != Role.KNIGHT && id <= 4; id++) {
                assertTrue(builds.getBuild(role, id).orElseThrow().getActiveSkills().isEmpty(), role.name() + id);
            }
        }
    }

    @Test
    @DisplayName("a role stored in upper case is found by its name")
    void aRoleStoredInUpperCaseIsFoundByItsName() {
        final GamerBuilds builds = database.row("KNIGHT", 3, true, null).load();

        assertEquals(3, builds.getActiveBuilds().get(Role.KNIGHT.getName()).getId());
    }

}
