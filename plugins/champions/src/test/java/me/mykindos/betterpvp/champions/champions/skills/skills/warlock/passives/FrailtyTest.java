package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Frailty: the warlock's melee hits deal extra damage to anyone below a share of their health, and enemies close by
 * who are that weak wither.
 */
@DisplayName("Frailty")
class FrailtyTest {

    private static final double HIT = 4.0;

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock warlock;
    private PlayerMock target;
    private Frailty frailty;
    private FrailtyInteraction interaction;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The wither and immune effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getEffects()).thenReturn(effects);
        warlock = server.addPlayer();
        target = server.addPlayer();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        frailty = new Frailty(champions, manager);
        frailty.loadConfig();
        interaction = interaction(2);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("works below 40% health at level 1 for 20% more damage, 10% and 5% more each level")
    void defaultNumbers() {
        assertEquals(0.4, frailty.getHealthPercent(1), 1e-9);
        assertEquals(0.5, frailty.getHealthPercent(2), 1e-9);
        assertEquals(0.2, frailty.getDamagePercent(1), 1e-9);
        assertEquals(0.25, frailty.getDamagePercent(2), 1e-9);
    }

    @Test
    @DisplayName("a hit on a target below the threshold deals a quarter more at level 2")
    void weakTargetsTakeMore() {
        target.setHealth(8);

        final DamageEvent hit = melee(target, warlock);
        interaction.hit(warlock, 2, hit);

        assertEquals(HIT * 1.25, hit.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("a target above the threshold, or an immune one, takes the normal hit")
    void healthyOrImmuneTargetsDont() {
        target.setHealth(12);
        final DamageEvent healthy = melee(target, warlock);
        interaction.hit(warlock, 2, healthy);

        target.setHealth(4);
        when(effects.hasEffect(target, EffectTypes.IMMUNE)).thenReturn(true);
        final DamageEvent immune = melee(target, warlock);
        interaction.hit(warlock, 2, immune);

        assertEquals(HIT, healthy.getModifiedDamage(), 1e-9);
        assertEquals(HIT, immune.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("a player without the skill adds nothing")
    void withoutTheSkill() {
        target.setHealth(2);

        final DamageEvent hit = melee(target, warlock);
        final InteractionContext context = new InteractionContext();
        context.set(InputMeta.DAMAGE_EVENT, hit);
        assertFalse(InteractionRuns.start(interaction(0), warlock, context).isSuccess());

        assertEquals(HIT, hit.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("weak enemies within five blocks wither, healthy or distant ones don't")
    void weakEnemiesNearbyWither() {
        final Location here = new Location(warlock.getWorld(), 0, 64, 0);
        // The nearby search only looks in loaded chunks
        warlock.getWorld().loadChunk(0, 0);
        warlock.teleport(here);
        target.teleport(here.clone().add(2, 0, 0));
        target.setHealth(6);
        final PlayerMock healthy = server.addPlayer();
        healthy.teleport(here.clone().add(0, 0, 2));
        final PlayerMock distant = server.addPlayer();
        distant.teleport(here.clone().add(20, 0, 0));
        distant.setHealth(2);
        interaction.aura(warlock, 2);

        verify(effects).addEffect(eq(target), eq(warlock), any(), eq(1), eq(1500L));
        verify(effects, never()).addEffect(eq(healthy), any(Player.class), any(), anyInt(), anyLong());
        verify(effects, never()).addEffect(eq(distant), any(Player.class), any(), anyInt(), anyLong());
    }

    private FrailtyInteraction interaction(int level) {
        return new FrailtyInteraction(frailty, InteractionRuns.levels(level), mock(SkillCosts.class), effects);
    }

    private static DamageEvent melee(Player damagee, Player damager) {
        return new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
    }
}
