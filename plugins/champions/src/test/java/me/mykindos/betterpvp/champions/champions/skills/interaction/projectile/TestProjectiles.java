package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.combat.BowChargeTracker;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import org.jetbrains.annotations.NotNull;

/**
 * Builds the projectile tracker and prepared arrows for tests outside their package.
 */
public final class TestProjectiles {

    private TestProjectiles() {
    }

    public static @NotNull SkillProjectiles of(@NotNull SkillLevelService levels) {
        return new SkillProjectiles(levels);
    }

    public static @NotNull PreparedArrows preparedArrows(@NotNull SkillProjectiles projectiles,
                                                         @NotNull DamageEventProcessor damage,
                                                         @NotNull BowChargeTracker charges) {
        return new PreparedArrows(projectiles, damage, charges);
    }
}
