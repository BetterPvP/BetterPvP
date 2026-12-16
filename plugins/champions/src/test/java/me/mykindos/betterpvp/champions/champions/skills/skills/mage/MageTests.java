package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Constructor;

/**
 * Builds what the mage skill tests need that is only built by injection elsewhere.
 */
public final class MageTests {

    private MageTests() {
    }

    /**
     * @return the projectiles the skills track, as the plugin builds them
     */
    public static @NotNull SkillProjectiles projectiles(@NotNull SkillLevelService levels) {
        try {
            final Constructor<SkillProjectiles> constructor = SkillProjectiles.class.getDeclaredConstructor(SkillLevelService.class);
            constructor.setAccessible(true);
            return constructor.newInstance(levels);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
