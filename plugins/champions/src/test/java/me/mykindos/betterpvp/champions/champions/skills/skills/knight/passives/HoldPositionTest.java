package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Hold Position: the knight plants their feet for a few seconds, taking Resistance II and Slowness III and losing
 * their jump and sprint. While they resist, hits don't knock them back.
 */
@DisplayName("Hold Position")
class HoldPositionTest {

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final Champions champions = mock(Champions.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock knight;
    private HoldPosition hold;
    private HoldPositionInteraction interaction;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getEffects()).thenReturn(effects);
        knight = server.addPlayer();
        when(champions.isEnabled()).thenReturn(true);
        when(champions.getName()).thenReturn("Champions");
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        hold = new HoldPosition(champions, manager);
        hold.loadConfig();
        interaction = new HoldPositionInteraction(hold, InteractionRuns.levels(2), mock(SkillCosts.class), champions,
                effects, mock(ToggleDrops.class));
    }

    @AfterEach
    void tearDown() {
        // The particle loop is still queued, and stops with its plugin
        server.getScheduler().cancelTasks(champions);
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("lasts 4 seconds at level 1 and a second more each level")
    void defaultNumbers() {
        assertEquals(4.0, hold.getDuration(1));
        assertEquals(5.0, hold.getDuration(2));
    }

    @Test
    @DisplayName("planting gives Resistance II and Slowness III and takes away jumping and sprinting for the duration")
    void plantingTheFeet() {
        knight.setSprinting(true);

        interaction.start(knight, 2, new InteractionContext());

        // Effect types made without a running Core can't be told apart, so they're checked by strength and count
        verify(effects).addEffect(eq(knight), eq(knight), any(), eq(2), eq(5000L));
        verify(effects).addEffect(eq(knight), eq(knight), any(), eq(3), eq(5000L));
        verify(effects, times(2)).addEffect(eq(knight), eq(knight), any(), eq(5000L));
        assertFalse(knight.isSprinting());
    }

    @Test
    @DisplayName("a knight with Resistance isn't knocked back, one without is")
    void resistanceStopsKnockback() {
        final DamageEvent unresisted = hit();
        interaction.steadfast(knight, unresisted);
        assertTrue(unresisted.isKnockback());

        knight.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 100, 1));
        final DamageEvent resisted = hit();
        interaction.steadfast(knight, resisted);
        assertFalse(resisted.isKnockback());
    }

    private DamageEvent hit() {
        return new DamageEvent(knight, server.addPlayer(), null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee");
    }
}
