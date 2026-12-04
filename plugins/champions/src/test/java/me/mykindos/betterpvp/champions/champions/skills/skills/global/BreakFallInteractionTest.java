package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Break Fall: fall damage is cut by 3 at level 1 and 3 more each level, and a fall that would deal no more than that
 * deals none. Other damage is left alone.
 */
@DisplayName("Break Fall")
class BreakFallInteractionTest {

    private PlayerMock player;
    private BreakFallInteraction interaction;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final BreakFall skill = new BreakFall(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        interaction = new BreakFallInteraction(skill, mock(SkillLevelService.class), mock(SkillCosts.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a fall is cut by the reduction for the level")
    void cutsFalls() {
        final DamageEvent fall = hit(EntityDamageEvent.DamageCause.FALL, 10);
        interaction.breakFall(2, fall);

        assertFalse(fall.isCancelled());
        assertEquals(4, fall.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("a fall no bigger than the reduction deals nothing")
    void smallFallsDealNothing() {
        final DamageEvent fall = hit(EntityDamageEvent.DamageCause.FALL, 3);
        interaction.breakFall(1, fall);

        assertTrue(fall.isCancelled());
    }

    @Test
    @DisplayName("other damage is left alone")
    void otherDamage() {
        final DamageEvent fire = hit(EntityDamageEvent.DamageCause.FIRE, 3);
        interaction.breakFall(1, fire);

        assertFalse(fire.isCancelled());
        assertEquals(3, fire.getModifiedDamage(), 1e-9);
    }

    private DamageEvent hit(EntityDamageEvent.DamageCause cause, double damage) {
        return new DamageEvent(player, null, null, new VanillaDamageCause(cause), damage, "Hit");
    }
}
