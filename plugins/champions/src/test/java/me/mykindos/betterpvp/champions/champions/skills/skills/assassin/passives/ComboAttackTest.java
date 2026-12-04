package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Combo Attack: each melee hit deals the combo so far as bonus damage, then adds 1 to it, up to 2 at level 1 and 1
 * more each level. The combo ends a second after the last hit.
 */
@DisplayName("Combo Attack")
class ComboAttackTest {

    private static final double HIT = 4.0;

    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private ServerMock server;
    private PlayerMock assassin;
    private PlayerMock target;
    private ActorStateStore state;
    private ComboAttackInteraction combo;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        assassin = server.addPlayer();
        target = server.addPlayer();
        state = InteractionRuns.state();
        combo = combo();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the combo builds by 1 a hit, capped at 3 at level 2")
    void buildsToTheCap() {
        final double[] dealt = new double[5];
        for (int i = 0; i < dealt.length; i++) {
            final DamageEvent hit = melee();
            combo.hit(assassin, 2, hit);
            dealt[i] = hit.getModifiedDamage();
        }

        assertEquals(HIT, dealt[0], 1e-9);
        assertEquals(HIT + 1, dealt[1], 1e-9);
        assertEquals(HIT + 2, dealt[2], 1e-9);
        assertEquals(HIT + 3, dealt[3], 1e-9);
        assertEquals(HIT + 3, dealt[4], 1e-9);
    }

    @Test
    @DisplayName("arrows don't build the combo")
    void onlyMelee() {
        combo.hit(assassin, 2, new DamageEvent(target, assassin, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), HIT, "Arrow"));

        assertFalse(state.get(assassin.getUniqueId(), ComboAttackInteraction.COMBO).isPresent());
    }

    @Test
    @DisplayName("the combo ends once no hit lands within the window")
    void endsAfterTheWindow() throws InterruptedException {
        combo.hit(assassin, 2, melee());
        combo.expire(assassin, 2);
        assertTrue(state.get(assassin.getUniqueId(), ComboAttackInteraction.COMBO).isPresent(), "still in the window");

        config.set("skills.assassin.comboattack.duration", 0.0);
        combo = combo();
        Thread.sleep(2);
        combo.expire(assassin, 2);
        assertFalse(state.get(assassin.getUniqueId(), ComboAttackInteraction.COMBO).isPresent());
    }

    private DamageEvent melee() {
        return new DamageEvent(target, assassin, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
    }

    private ComboAttackInteraction combo() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final ComboAttack skill = new ComboAttack(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        return new ComboAttackInteraction(skill, InteractionRuns.levels(2), mock(SkillCosts.class), state);
    }
}
