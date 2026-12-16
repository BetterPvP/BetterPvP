package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.entity.Player;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Fortify: the brute takes 10% less damage at level 1 and 10% less again each level, and deals that much less too.
 */
@DisplayName("Fortify")
class FortifyTest {

    private static final double HIT = 10.0;

    private ServerMock server;
    private PlayerMock brute;
    private PlayerMock other;
    private int fortifyLevel;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        brute = server.addPlayer();
        other = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("takes 10% less at level 1 and 20% less at level 2")
    void takesLess() {
        assertEquals(9.0, hit(brute, other, fortify(1)), 1e-9);
        assertEquals(8.0, hit(brute, other, fortify(2)), 1e-9);
    }

    @Test
    @DisplayName("deals the same share less")
    void dealsLess() {
        assertEquals(9.0, hit(other, brute, fortify(1)), 1e-9);
        assertEquals(8.0, hit(other, brute, fortify(2)), 1e-9);
    }

    @Test
    @DisplayName("without the skill nothing changes")
    void withoutTheSkill() {
        assertEquals(HIT, hit(brute, other, fortify(0)), 1e-9);
        assertEquals(HIT, hit(other, brute, fortify(0)), 1e-9);
    }

    private double hit(Player damagee, Player damager, FortifyInteraction fortify) {
        final DamageEvent hit = new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
        // Fortify runs on the brute's own hits, both taken and dealt, so it only sees hits where the brute is a side
        final int level = damagee == brute || damager == brute ? fortifyLevel : 0;
        if (level > 0) {
            fortify.weaken(level, hit);
        }
        return hit.getModifiedDamage();
    }

    private FortifyInteraction fortify(int level) {
        fortifyLevel = level;
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Fortify skill = new Fortify(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        return new FortifyInteraction(skill, InteractionRuns.levels(level), mock(SkillCosts.class));
    }
}
