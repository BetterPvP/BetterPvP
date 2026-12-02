package me.mykindos.betterpvp.champions.item.projectile;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.Interaction;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * An item ability's projectile deals its damage through the processor it was given: the Meridian Beam hits what it
 * lands on.
 */
class MeridianBeamDamageTest {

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
    void theBeamHitsWhatItLandsOnThroughTheProcessor() {
        final PlayerMock caster = server.addPlayer();
        final PlayerMock target = server.addPlayer();
        final MeridianBeam beam = new MeridianBeam(caster, caster.getLocation(), 0.5, 1000, 6.0,
                mock(Interaction.class), processor);

        beam.onImpact(target.getLocation(), new RayTraceResult(new Vector(), target));

        final ArgumentCaptor<DamageEvent> hit = ArgumentCaptor.forClass(DamageEvent.class);
        verify(processor).processDamageEvent(hit.capture());
        assertSame(target, hit.getValue().getDamagee());
        assertSame(caster, hit.getValue().getDamager());
        assertEquals(6.0, hit.getValue().getDamage());
    }
}
