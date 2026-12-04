package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import org.bukkit.util.Vector;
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
 * Colossus: knockback the brute takes is cut by 15% a level. Other pushes, like a leap, are left alone.
 */
@DisplayName("Colossus")
class ColossusTest {

    private ServerMock server;
    private PlayerMock brute;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        brute = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("knockback is cut by 15% at level 1 and 45% at level 3")
    void knockbackIsCut() {
        assertEquals(0.85, push(colossus(1), VelocityType.KNOCKBACK), 1e-9);
        assertEquals(0.55, push(colossus(3), VelocityType.KNOCKBACK_CUSTOM), 1e-9);
    }

    @Test
    @DisplayName("a push that isn't knockback, or a brute without the skill, keeps its full strength")
    void otherPushesKeepTheirStrength() {
        assertEquals(1.0, push(colossus(3), VelocityType.CUSTOM), 1e-9);
        assertEquals(1.0, push(colossus(0), VelocityType.KNOCKBACK), 1e-9);
    }

    private double push(ColossusInteraction colossus, VelocityType type) {
        final CustomEntityVelocityEvent event = new CustomEntityVelocityEvent(brute, null, type, new Vector(1, 0, 0));
        colossus.onCustomVelocity(event);
        return event.getVector().getX();
    }

    private static ColossusInteraction colossus(int level) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Colossus skill = new Colossus(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        return new ColossusInteraction(skill, InteractionRuns.levels(level), mock(SkillCosts.class));
    }
}
