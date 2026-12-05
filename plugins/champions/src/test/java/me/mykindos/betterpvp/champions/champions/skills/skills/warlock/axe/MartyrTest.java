package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Martyr (CLANS-304): each shield of the barrier counts the damage it takes off, and when one breaks on its last hit
 * everyone the barrier covers is healed by what that shield absorbed. Blood Barrier's own shields heal nobody.
 */
@DisplayName("Martyr")
class MartyrTest {

    private final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private HealablePlayer warlock;
    private HealablePlayer ally;
    private BloodBarrierInteraction barrier;

    @BeforeEach
    void setUp() {
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        server = MockBukkit.mock();
        warlock = new HealablePlayer(server, "Warlock");
        ally = new HealablePlayer(server, "Ally");
        server.addPlayer(warlock);
        server.addPlayer(ally);

        final Champions champions = mock(Champions.class);
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        // As shipped in skills.yml: 3 hits at 30% less damage
        config.set("skills.warlock.bloodbarrier.damageReduction", 0.3);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final BloodBarrier skill = new BloodBarrier(champions, manager);
        skill.loadConfig();
        barrier = new BloodBarrierInteraction(skill, InteractionRuns.levels(1), mock(SkillCosts.class), champions,
                manager);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a shield breaking on its third hit heals everyone it covers by the 30% it took off those hits")
    void breakHealsTheCovered() {
        cover(true);
        warlock.setHealth(10);
        ally.setHealth(10);

        barrier.onDamage(hit(ally, 10));
        barrier.onDamage(hit(ally, 10));
        assertEquals(10.0, warlock.getHealth(), 1e-9, "not broken yet");
        assertEquals(10.0, ally.getHealth(), 1e-9);

        final DamageEvent last = hit(ally, 10);
        barrier.onDamage(last);
        assertEquals(7.0, last.getModifiedDamage(), 1e-9, "the last hit is still reduced");
        assertEquals(19.0, warlock.getHealth(), 1e-9);
        assertEquals(19.0, ally.getHealth(), 1e-9);

        barrier.onDamage(hit(ally, 10));
        assertEquals(19.0, warlock.getHealth(), 1e-9, "it only heals once");
    }

    @Test
    @DisplayName("each shield heals by its own hits")
    void eachShieldItsOwn() {
        cover(true);
        warlock.setHealth(5);
        ally.setHealth(5);

        barrier.onDamage(hit(warlock, 10));
        barrier.onDamage(hit(ally, 4));
        barrier.onDamage(hit(ally, 4));
        barrier.onDamage(hit(ally, 2));

        assertEquals(8.0, warlock.getHealth(), 1e-9);
        assertEquals(8.0, ally.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("Blood Barrier's own shields heal nobody when they break")
    void bloodBarrierHealsNobody() {
        cover(false);
        warlock.setHealth(10);
        ally.setHealth(10);

        for (int i = 0; i < 3; i++) {
            barrier.onDamage(hit(ally, 10));
        }

        assertEquals(10.0, warlock.getHealth(), 1e-9);
        assertEquals(10.0, ally.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("Martyr is Blood Barrier with Martyr shields")
    void wrapsBloodBarrier() {
        assertSame(barrier, new MartyrInteraction(barrier).getBase());
    }

    private void cover(boolean martyr) {
        final Set<UUID> group = new LinkedHashSet<>(Set.of(warlock.getUniqueId(), ally.getUniqueId()));
        barrier.shield(warlock, 1, 15_000, martyr ? group : null);
        barrier.shield(ally, 1, 15_000, martyr ? group : null);
    }

    private DamageEvent hit(Player damagee, double damage) {
        return new DamageEvent(damagee, server.addPlayer(), null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), damage, "Melee");
    }

    /** MockBukkit can't heal a player, so this one heals the way a real one does. */
    private static final class HealablePlayer extends PlayerMock {

        HealablePlayer(ServerMock server, String name) {
            super(server, name);
        }

        @Override
        public void heal(double amount) {
            setHealth(Math.min(getMaxHealth(), getHealth() + amount));
        }
    }
}
