package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.bukkit.plugin.java.JavaPlugin;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Stampede: each stretch of sprinting adds a speed stack up to the cap, and the next melee hit spends the stacks on
 * bonus damage and swaps vanilla knockback for its own. Taking a hit loses them.
 */
@DisplayName("Stampede")
class StampedeTest {

    private static final double BASE_HIT = 4.0;

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock brute;
    private PlayerMock target;
    private Stampede stampede;
    private StampedeInteraction interaction;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The speed effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getEffects()).thenReturn(effects);
        brute = new DryPlayer(server, "Brute");
        server.addPlayer(brute);
        target = server.addPlayer();
        // A stack every tick, so the test needn't wait out real seconds
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("skills.brute.stampede.durationPerStack", 0.0);
        config.set("skills.brute.stampede.durationPerStackDecreasePerLevel", 0.0);
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final ActorStateStore state = InteractionRuns.state();
        stampede = new Stampede(champions, manager, state);
        stampede.loadConfig();
        interaction = new StampedeInteraction(stampede, InteractionRuns.levels(2), mock(SkillCosts.class), effects,
                state);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("level 2 takes 3 seconds a stack and adds 1 damage per stack, with the defaults")
    void defaultNumbers() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Stampede defaults = new Stampede(champions, manager, InteractionRuns.state());
        defaults.loadConfig();

        assertEquals(4.0, defaults.getDurationPerStack(1));
        assertEquals(3.0, defaults.getDurationPerStack(2));
        assertEquals(0.5, defaults.getDamage(1));
        assertEquals(1.0, defaults.getDamage(2));
        assertEquals(0.25, defaults.getBonusKnockback(2));
    }

    @Test
    @DisplayName("sprinting stacks speed one level at a time up to three")
    void sprintingStacksUpToTheCap() {
        brute.setSprinting(true);

        for (int tick = 0; tick < 6; tick++) {
            tick();
        }

        for (int strength = 1; strength <= 3; strength++) {
            verify(effects, Mockito.atLeastOnce()).addEffect(eq(brute), eq(brute), any(), eq("Stampede"), eq(strength),
                    anyLong(), anyBoolean());
        }
        verify(effects, never()).addEffect(any(), any(), any(), anyString(), eq(4), anyLong(), anyBoolean());
    }

    @Test
    @DisplayName("a hit after three stacks deals three stacks of bonus damage and spends them")
    void aHitSpendsTheStacks() {
        sprintStacks(3);

        final DamageEvent hit = melee(target, brute);
        interaction.hit(brute, 2, hit);

        assertEquals(BASE_HIT + 3 * stampede.getDamage(2), hit.getModifiedDamage(), 1e-9);
        assertFalse(hit.isKnockback(), "Stampede's own knockback replaces vanilla's");

        final DamageEvent next = melee(target, brute);
        interaction.hit(brute, 2, next);
        assertEquals(BASE_HIT, next.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("a sneaking hit, or one without stacks, adds nothing")
    void noBonusWithoutStacksOrWhileSneaking() {
        final DamageEvent unstacked = melee(target, brute);
        interaction.hit(brute, 2, unstacked);
        assertEquals(BASE_HIT, unstacked.getModifiedDamage(), 1e-9);
        assertTrue(unstacked.isKnockback());

        sprintStacks(2);
        brute.setSneaking(true);
        final DamageEvent sneaking = melee(target, brute);
        interaction.hit(brute, 2, sneaking);
        assertEquals(BASE_HIT, sneaking.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("taking a hit loses every stack and the speed")
    void takingAHitLosesTheStacks() {
        sprintStacks(2);

        interaction.struck(brute);

        verify(effects, Mockito.atLeastOnce()).removeEffect(eq(brute), any(), eq("Stampede"));
        final DamageEvent hit = melee(target, brute);
        interaction.hit(brute, 2, hit);
        assertEquals(BASE_HIT, hit.getModifiedDamage(), 1e-9);
    }

    @Test
    @DisplayName("stopping sprinting ends the stampede")
    void stoppingEndsIt() {
        sprintStacks(2);

        brute.setSprinting(false);
        tick();

        verify(effects, times(1)).removeEffect(eq(brute), any(), eq("Stampede"));
        final DamageEvent hit = melee(target, brute);
        interaction.hit(brute, 2, hit);
        assertEquals(BASE_HIT, hit.getModifiedDamage(), 1e-9);
    }

    /** A stack needs strictly more than its duration to pass, so even a zero duration needs the clock to move. */
    private void tick() {
        try {
            Thread.sleep(2);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        interaction.update(brute, 2);
    }

    /** Sprints until {@code stacks} stacks are built: one tick to start, then one stack a tick. */
    private void sprintStacks(int stacks) {
        brute.setSprinting(true);
        for (int tick = 0; tick <= stacks; tick++) {
            tick();
        }
        verify(effects, Mockito.atLeastOnce()).addEffect(eq(brute), eq(brute), any(), eq("Stampede"), eq(stacks),
                anyLong(), anyBoolean());
    }

    /** A player on dry land: MockBukkit can't say whether a player is in a bubble column. */
    private static final class DryPlayer extends PlayerMock {

        DryPlayer(ServerMock server, String name) {
            super(server, name);
        }

        @Override
        public boolean isInBubbleColumn() {
            return false;
        }
    }

    private static DamageEvent melee(Player damagee, Player damager) {
        return new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), BASE_HIT, "Melee");
    }
}
