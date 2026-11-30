package me.mykindos.betterpvp.champions.champions.builds.repository;

import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("A skill disabled while its build loads survives the build's next save")
class BuildRepositoryTest {

    private final Skill disabled = skill("Disabled", false);
    private final Skill enabled = skill("Enabled", true);
    private final FakeBuildDatabase database = new FakeBuildDatabase().skill(disabled).skill(enabled);

    @Test
    @DisplayName("the disabled skill is written back unchanged")
    void aDisabledSkillIsWrittenBackUnchanged() {
        final RoleBuild build = loadBuildWithSword("Disabled,3");

        database.repository().update(build);

        assertEquals(1, database.writes.size());
        assertTrue(Arrays.asList(database.writes.getFirst()).contains("Disabled,3"),
                Arrays.toString(database.writes.getFirst()));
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
        database.repository().update(build);

        assertEquals(RoleBuild.MAX_POINTS, build.getPoints());
        final Object[] write = database.writes.getFirst();
        assertTrue(Arrays.asList(write).contains("Enabled,1"), Arrays.toString(write));
        assertTrue(Arrays.stream(write).noneMatch("Disabled,3"::equals), Arrays.toString(write));
    }

    private RoleBuild loadBuildWithSword(String sword) {
        return database.row("Knight", 1, false, sword).load().getBuilds().getFirst();
    }

    private static Skill skill(String name, boolean isEnabled) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(SkillType.SWORD);
        when(skill.isEnabled()).thenReturn(isEnabled);
        when(skill.getMaxLevel()).thenReturn(5);
        return skill;
    }
}
