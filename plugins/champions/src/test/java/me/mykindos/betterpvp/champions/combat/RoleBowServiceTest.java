package me.mykindos.betterpvp.champions.combat;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Each class that uses a bow has its own arrow damage, falling back to the base arrow damage, and can be set to
 * fire only with a bow skill prepared. Classes without a bow always use the base.
 */
@DisplayName("Class bows")
class RoleBowServiceTest {

    @Test
    @DisplayName("every class lands 6 with nothing set")
    void defaults() {
        final RoleBowService bows = bows(new ExtendedYamlConfiguration());

        assertEquals(6.0, bows.getBaseArrowDamage());
        assertEquals(6.0, bows.getArrowDamage(null));
        for (Role role : Role.values()) {
            assertEquals(6.0, bows.getArrowDamage(role), role.name());
            assertFalse(bows.isOnlyWhilePrepared(role), role.name());
        }
    }

    @Test
    @DisplayName("a bow class takes its own damage and prepared-only rule, a class without a bow doesn't")
    void perClassSettings() {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("combat.arrow-base-damage", 5.0);
        config.set("class.ranger.bow.arrowDamage", 7.5);
        config.set("class.assassin.bow.onlyWhilePrepared", true);
        config.set("class.knight.bow.arrowDamage", 20.0);
        config.set("class.knight.bow.onlyWhilePrepared", true);

        final RoleBowService bows = bows(config);

        assertEquals(7.5, bows.getArrowDamage(Role.RANGER));
        assertEquals(5.0, bows.getArrowDamage(Role.ASSASSIN));
        assertEquals(5.0, bows.getArrowDamage(Role.KNIGHT));
        assertTrue(bows.isOnlyWhilePrepared(Role.ASSASSIN));
        assertFalse(bows.isOnlyWhilePrepared(Role.RANGER));
        assertFalse(bows.isOnlyWhilePrepared(Role.KNIGHT));
    }

    @Test
    @DisplayName("reloading drops settings that were removed")
    void reloadReplaces() {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("class.ranger.bow.arrowDamage", 9.0);
        config.set("class.assassin.bow.onlyWhilePrepared", true);
        final RoleBowService bows = bows(config);

        bows.loadConfig(new ExtendedYamlConfiguration());

        assertEquals(6.0, bows.getArrowDamage(Role.RANGER));
        assertFalse(bows.isOnlyWhilePrepared(Role.ASSASSIN));
    }

    private static RoleBowService bows(ExtendedYamlConfiguration config) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig()).thenReturn(config);
        return new RoleBowService(champions);
    }
}
