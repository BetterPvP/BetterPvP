package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Smoke Bomb: while smoked, melee hits on the assassin are cancelled and poison doesn't reveal them, but other damage
 * does. A melee hit of their own cancels within a moment of the cast, and reveals them after it.
 */
@DisplayName("Smoke Bomb")
class SmokeBombTest {

    private ServerMock server;
    private PlayerMock assassin;
    private PlayerMock enemy;
    private ActorStateStore state;
    private SmokeBombInteraction smoke;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        assassin = server.addPlayer();
        enemy = server.addPlayer();
        state = InteractionRuns.state();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final SmokeBomb skill = new SmokeBomb(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        smoke = new SmokeBombInteraction(skill, InteractionRuns.levels(1), mock(SkillCosts.class),
                mock(ToggleDrops.class), mock(EffectManager.class), state);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("melee taken is cancelled, poison leaves the smoke up, and fall damage ends it")
    void damageTaken() {
        smoked(0);

        final DamageEvent melee = hit(assassin, enemy, EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        smoke.taken(assassin, melee);
        assertTrue(melee.isCancelled());
        assertTrue(smoke.isSmoked(assassin));

        smoke.taken(assassin, hit(assassin, null, EntityDamageEvent.DamageCause.POISON));
        assertTrue(smoke.isSmoked(assassin));

        smoke.taken(assassin, hit(assassin, null, EntityDamageEvent.DamageCause.FALL));
        assertFalse(smoke.isSmoked(assassin));
    }

    @Test
    @DisplayName("a melee hit right after the cast is cancelled, and one later reveals the assassin")
    void damageDealt() {
        smoked(System.currentTimeMillis());
        final DamageEvent early = hit(enemy, assassin, EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        smoke.dealt(assassin, early);
        assertTrue(early.isCancelled());
        assertTrue(smoke.isSmoked(assassin));

        smoked(0);
        final DamageEvent later = hit(enemy, assassin, EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        smoke.dealt(assassin, later);
        assertFalse(later.isCancelled());
        assertFalse(smoke.isSmoked(assassin));
    }

    private void smoked(long castAt) {
        state.set(assassin.getUniqueId(), SmokeBombInteraction.SMOKED, castAt);
    }

    private static DamageEvent hit(PlayerMock damagee, PlayerMock damager, EntityDamageEvent.DamageCause cause) {
        return new DamageEvent(damagee, damager, null, new VanillaDamageCause(cause), 4.0, "Hit");
    }
}
