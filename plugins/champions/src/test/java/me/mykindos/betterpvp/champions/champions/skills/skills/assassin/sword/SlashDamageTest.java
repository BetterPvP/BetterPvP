package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A sword skill deals its damage through the processor it was given: Slash hits whoever its swipe reaches.
 */
class SlashDamageTest {

    private final DamageEventProcessor processor = mock(DamageEventProcessor.class);
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void slashHitsItsTargetThroughTheProcessor() {
        final PlayerMock assassin = server.addPlayer();
        final PlayerMock target = server.addPlayer();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final ChampionsManager manager = mock(ChampionsManager.class, Answers.RETURNS_DEEP_STUBS);
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        final Slash slash = new Slash(champions, manager,
                mock(TeleportRules.class), processor);

        slash.hit(assassin, 1, target);

        final ArgumentCaptor<DamageEvent> hit = ArgumentCaptor.forClass(DamageEvent.class);
        verify(processor).processDamageEvent(hit.capture());
        assertSame(target, hit.getValue().getDamagee());
        assertSame(assassin, hit.getValue().getDamager());
        assertEquals(slash.getDamage(1), hit.getValue().getDamage());
    }
}
