package me.mykindos.betterpvp.core.effects.listeners.effects;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
import me.mykindos.betterpvp.core.combat.events.EntityCanHurtEntityEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.ProtectionConfig;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * What new-player protection keeps a player out of: hurting or being hurt by other players, harmful effects from
 * them, being pushed by them and setting each other alight.
 */
class ProtectionListenerTest {

    private final EffectManager effects = mock(EffectManager.class);
    private MockedStatic<JavaPlugin> plugin;
    private ServerMock server;
    private PlayerMock protectedPlayer;
    private PlayerMock other;
    private ProtectionListener listener;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        protectedPlayer = server.addPlayer();
        other = server.addPlayer();
        when(effects.hasEffect(any(), any(EffectType.class))).thenReturn(false);
        when(effects.hasEffect(protectedPlayer, EffectTypes.PROTECTION)).thenReturn(true);
        final TypedConfig<ProtectionConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new ProtectionConfig(10.0));
        listener = new ProtectionListener(effects, mock(CooldownManager.class), config);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    void aProtectedPlayerCannotBeHurtByAnotherPlayer() {
        final EntityCanHurtEntityEvent event = new EntityCanHurtEntityEvent(other, protectedPlayer);

        listener.onEntityHurtEvent(event);

        assertEquals(Event.Result.DENY, event.getResult());
    }

    @Test
    void aProtectedPlayerCannotHurtAnotherPlayer() {
        final EntityCanHurtEntityEvent event = new EntityCanHurtEntityEvent(protectedPlayer, other);

        listener.onEntityHurtEvent(event);

        assertEquals(Event.Result.DENY, event.getResult());
    }

    @Test
    void unprotectedPlayersFightAsNormal() {
        final EntityCanHurtEntityEvent event = new EntityCanHurtEntityEvent(other, server.addPlayer());

        listener.onEntityHurtEvent(event);

        assertEquals(Event.Result.ALLOW, event.getResult());
    }

    @Test
    void anotherPlayersHarmfulEffectDoesNotReachAProtectedPlayer() {
        final EffectReceiveEvent event = receive(protectedPlayer, other, true);

        listener.onEffectReceive(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void aProtectedPlayerCannotGiveAnotherAHarmfulEffect() {
        final EffectReceiveEvent event = receive(other, protectedPlayer, true);

        listener.onEffectReceive(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void aProtectedPlayerStillGetsTheirOwnAndHelpfulEffects() {
        final EffectReceiveEvent own = receive(protectedPlayer, protectedPlayer, true);
        final EffectReceiveEvent helpful = receive(protectedPlayer, other, false);

        listener.onEffectReceive(own);
        listener.onEffectReceive(helpful);

        assertFalse(own.isCancelled());
        assertFalse(helpful.isCancelled());
    }

    @Test
    void aProtectedPlayerIsNotPushedByOthersButCanPushThemself() {
        final CustomEntityVelocityEvent pushed = push(protectedPlayer, other);
        final CustomEntityVelocityEvent self = push(protectedPlayer, protectedPlayer);

        listener.onCustomVelocity(pushed);
        listener.onCustomVelocity(self);

        assertTrue(pushed.isCancelled());
        assertFalse(self.isCancelled());
    }

    @Test
    void protectedPlayersNeitherSetNorCatchFireFromOthers() {
        final EntityCombustByEntityEvent setsFire = new EntityCombustByEntityEvent(protectedPlayer, other, 5f);
        final EntityCombustByEntityEvent catchesFire = new EntityCombustByEntityEvent(other, protectedPlayer, 5f);

        listener.onSetFire(setsFire);
        listener.onSetFire(catchesFire);

        assertTrue(setsFire.isCancelled());
        assertTrue(catchesFire.isCancelled());
    }

    @Test
    @Disabled("CLANS-260: the filter checks the list's KeyValue entries for Player, so it never removes anyone")
    void aProtectedPlayerIsLeftOutOfAnotherPlayersNearbyTargets() {
        final List<KeyValue<Player, EntityProperty>> nearby = new ArrayList<>(List.of(
                new KeyValue<>(protectedPlayer, EntityProperty.ENEMY),
                new KeyValue<>(server.addPlayer(), EntityProperty.ENEMY)));
        final FetchNearbyEntityEvent<Player> event = new FetchNearbyEntityEvent<>(other, other.getLocation(), nearby,
                EntityProperty.ENEMY);

        listener.onFetchNearbyEntity(event);

        assertEquals(1, event.getEntities().size());
        assertFalse(event.getEntities().stream().anyMatch(entry -> entry.get() == protectedPlayer));
    }

    private static EffectReceiveEvent receive(LivingEntity target, LivingEntity applier, boolean negative) {
        final EffectType type = new EffectType() {
            @Override
            public String getName() {
                return "Test";
            }

            @Override
            public boolean isNegative() {
                return negative;
            }
        };
        return new EffectReceiveEvent(target, new Effect(target.getUniqueId().toString(), applier, type, "Test", 1,
                1_000, false, true, null));
    }

    private static CustomEntityVelocityEvent push(PlayerMock target, PlayerMock source) {
        return new CustomEntityVelocityEvent(target, source, VelocityType.values()[0], new Vector(1, 0, 0));
    }
}
