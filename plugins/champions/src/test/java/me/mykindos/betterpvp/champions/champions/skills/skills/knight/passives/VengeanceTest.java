package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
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
 * Vengeance: every hit the knight takes from a player adds damage to their next melee hit, up to a cap. The hit
 * spends it, and so does dying or going six seconds after a strike without landing another.
 */
@DisplayName("Vengeance")
class VengeanceTest {

    private static final double HIT = 4.0;

    private final Champions champions = mock(Champions.class);
    private ServerMock server;
    private PlayerMock knight;
    private PlayerMock enemy;
    private Vengeance skill;
    private VengeanceInteraction vengeance;
    private ActorStateStore state;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        knight = server.addPlayer();
        enemy = server.addPlayer();
        when(champions.isEnabled()).thenReturn(true);
        when(champions.getName()).thenReturn("Champions");
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        skill = new Vengeance(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        state = InteractionRuns.state();
        vengeance = new VengeanceInteraction(skill, InteractionRuns.levels(2), mock(SkillCosts.class), state);
    }

    @AfterEach
    void tearDown() {
        server.getScheduler().cancelTasks(champions);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("adds 0.75 a hit taken at level 1 and a quarter more each level, capped at 1.5 and half a point more each level")
    void defaultNumbers() {
        assertEquals(0.75, skill.getDamage(1));
        assertEquals(1.0, skill.getDamage(2));
        assertEquals(1.5, skill.getMaxDamage(1));
        assertEquals(2.0, skill.getMaxDamage(2));
    }

    @Test
    @DisplayName("one hit taken adds 1 to the next hit at level 2, and that hit spends it")
    void hitsTakenAddDamage() {
        takeHits(1);

        assertEquals(HIT + 1.0, strike(), 1e-9);
        assertEquals(HIT, strike(), 1e-9);
    }

    @Test
    @DisplayName("five hits taken still add only the cap of 2")
    void theBonusIsCapped() {
        takeHits(5);

        assertEquals(HIT + 2.0, strike(), 1e-9);
    }

    @Test
    @DisplayName("damage from something other than a player doesn't count, and an arrow doesn't spend the bonus")
    void onlyPlayerHitsCountAndMeleeSpends() {
        vengeance.onDamaged(knight, new DamageEvent(knight, null, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.FALL), 2.0, "Fall"));
        assertEquals(HIT, strike(), 1e-9);

        takeHits(1);
        final DamageEvent arrow = new DamageEvent(enemy, knight, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), HIT, "Arrow");
        vengeance.onHit(knight, 2, arrow);
        assertEquals(HIT, arrow.getModifiedDamage(), 1e-9);
        assertEquals(HIT + 1.0, strike(), 1e-9);
    }

    @Test
    @DisplayName("dying clears what was stored")
    void deathClears() {
        takeHits(2);

        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(knight);
        state.onDeath(death);

        assertEquals(HIT, strike(), 1e-9);
    }

    @Test
    @DisplayName("hits stored after a strike are forgotten six seconds after it")
    void theStoreExpires() {
        strike();
        takeHits(2);
        final long resetAt = state.get(knight.getUniqueId(), VengeanceInteraction.RESET_AT).orElseThrow();
        assertEquals(6000.0, resetAt - System.currentTimeMillis(), 100.0);

        // Six seconds on
        state.set(knight.getUniqueId(), VengeanceInteraction.RESET_AT, System.currentTimeMillis() - 1);

        assertEquals(HIT, strike(), 1e-9);
    }

    private void takeHits(int hits) {
        for (int i = 0; i < hits; i++) {
            vengeance.onDamaged(knight, new DamageEvent(knight, enemy, null,
                    new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 2.0, "Melee"));
        }
    }

    private double strike() {
        final DamageEvent hit = new DamageEvent(enemy, knight, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
        vengeance.onHit(knight, 2, hit);
        return hit.getModifiedDamage();
    }
}
