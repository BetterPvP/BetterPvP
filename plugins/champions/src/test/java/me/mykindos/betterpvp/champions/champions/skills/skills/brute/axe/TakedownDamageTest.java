package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.effects.EffectManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * An axe skill deals its damage through the processor it was given: Takedown hits its target and recoils on its user.
 */
class TakedownDamageTest {

    private final DamageEventProcessor processor = mock(DamageEventProcessor.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // Takedown slows both sides afterwards, and the effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    void takedownHitsTheTargetAndRecoilsThroughTheProcessor() {
        final PlayerMock brute = server.addPlayer();
        final PlayerMock target = server.addPlayer();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final ChampionsManager championsManager = mock(ChampionsManager.class, Answers.RETURNS_DEEP_STUBS);
        when(championsManager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        final Takedown takedown = new Takedown(champions, championsManager);
        final TakedownInteraction interaction = new TakedownInteraction(takedown, InteractionRuns.levels(1),
                mock(SkillCosts.class), mock(TaskScheduler.class), mock(EffectManager.class), InteractionRuns.state(),
                processor);

        interaction.doTakedown(brute, 1, target);

        final ArgumentCaptor<DamageEvent> hits = ArgumentCaptor.forClass(DamageEvent.class);
        verify(processor, times(2)).processDamageEvent(hits.capture());
        final List<DamageEvent> events = hits.getAllValues();
        assertSame(target, events.get(0).getDamagee());
        assertSame(brute, events.get(0).getDamager());
        assertEquals(takedown.getDamage(1), events.get(0).getDamage());
        assertSame(brute, events.get(1).getDamagee());
        assertSame(target, events.get(1).getDamager());
    }
}
