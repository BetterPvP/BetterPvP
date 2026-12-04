package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import org.jetbrains.annotations.NotNull;

/**
 * Builds the projectile tracker for tests outside its package.
 */
public final class TestProjectiles {

    private TestProjectiles() {
    }

    public static @NotNull SkillProjectiles of(@NotNull SkillLevelService levels) {
        return new SkillProjectiles(levels);
    }
}
