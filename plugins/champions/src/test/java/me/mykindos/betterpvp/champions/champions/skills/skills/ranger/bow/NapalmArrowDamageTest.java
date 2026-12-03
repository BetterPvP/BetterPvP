package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.entity.Player;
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
 * A bow skill deals its damage through the processor it was given: Napalm Arrow's fire hits whoever it lands on.
 */
class NapalmArrowDamageTest {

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
    void napalmHitsWhoItLandsOnThroughTheProcessor() {
        final PlayerMock ranger = server.addPlayer();
        final PlayerMock target = server.addPlayer();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final ChampionsManager championsManager = mock(ChampionsManager.class, Answers.RETURNS_DEEP_STUBS);
        when(championsManager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        final NapalmArrow napalm = new NapalmArrow(champions, championsManager, processor) {
            @Override
            protected int getLevel(Player player) {
                return 1;
            }
        };

        napalm.onThrowableHit(mock(ThrowableItem.class), ranger, target);

        final ArgumentCaptor<DamageEvent> hit = ArgumentCaptor.forClass(DamageEvent.class);
        verify(processor).processDamageEvent(hit.capture());
        assertSame(target, hit.getValue().getDamagee());
        assertSame(ranger, hit.getValue().getDamager());
        assertEquals(napalm.getDamage(1), hit.getValue().getDamage());
    }
}
