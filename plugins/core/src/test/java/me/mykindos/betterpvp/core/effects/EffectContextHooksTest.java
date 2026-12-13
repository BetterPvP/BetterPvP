package me.mykindos.betterpvp.core.effects;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.effects.types.negative.DeathsCurseEffect;
import me.mykindos.betterpvp.core.effects.types.negative.EntangledEffect;
import me.mykindos.betterpvp.core.effects.types.positive.RegenerationEffect;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Effect types reach their services through the context their hook is called with, never through Core's injector.
 */
class EffectContextHooksTest {

    private final EffectContext context = mock(EffectContext.class);
    private final ClientManager clientManager = mock(ClientManager.class, Answers.RETURNS_DEEP_STUBS);
    private final DamageLogManager damageLogManager = mock(DamageLogManager.class);
    private final EntityHealthService healthService = mock(EntityHealthService.class);
    private MockedStatic<JavaPlugin> plugin;
    private ServerMock server;
    private PlayerMock target;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        target = server.addPlayer();
        when(context.clientManager()).thenReturn(clientManager);
        when(context.damageLogManager()).thenReturn(damageLogManager);
        when(context.entityHealthService()).thenReturn(healthService);
        plugin = Mockito.mockStatic(JavaPlugin.class);
        final Core core = mock(Core.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        when(context.core()).thenReturn(core);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    // Healing itself goes through UtilEntity, which loads the server's own classes that MockBukkit lacks, so only the
    // wait between heals can be checked here
    @Test
    void regenerationLeavesTheServicesAloneUntilItsNextHealIsDue() {
        final RegenerationEffect regeneration = new RegenerationEffect();
        regeneration.lastHeal.put(target, System.currentTimeMillis() + 10_000);

        regeneration.onTick(target, effect(target, regeneration, 1000), context);

        Mockito.verifyNoInteractions(healthService, clientManager);
    }

    @Test
    void deathsCurseLogsAnUnstoppableHitFromItsApplierWhenItRunsOut() {
        final PlayerMock applier = server.addPlayer();

        new DeathsCurseEffect().onExpire(target, effect(applier, new DeathsCurseEffect(), -50), false, context);

        final ArgumentCaptor<DamageLog> log = ArgumentCaptor.forClass(DamageLog.class);
        verify(damageLogManager).add(eq(target), log.capture());
        assertSame(applier, log.getValue().getDamager());
        assertEquals(Double.POSITIVE_INFINITY, log.getValue().getDamage());
    }

    @Test
    void deathsCurseLogsNothingWhenRemovedEarly() {
        new DeathsCurseEffect().onExpire(target, effect(target, new DeathsCurseEffect(), 60_000), false, context);

        verify(damageLogManager, never()).add(eq(target), Mockito.any());
        verify(healthService, never()).getMaxHealth(Mockito.any());
        Mockito.verifyNoInteractions(clientManager);
        assertEquals(20.0, target.getHealth(), 0.001);
    }

    @Test
    void entangledBuildsItsVineWithTheEffectManagerFromTheContext() {
        when(context.effectManager()).thenReturn(mock(EffectManager.class));

        new EntangledEffect().onReceive(target, effect(server.addPlayer(), new EntangledEffect(), 2000), context);

        verify(context).effectManager();
    }

    private Effect effect(PlayerMock applier, EffectType type, long length) {
        // Effects run 50ms past their length, so a length of -50 ends now and reads as run out
        return new Effect(UUID.randomUUID().toString(), applier, type, type.getName(), 1, length, false, true, null);
    }
}
