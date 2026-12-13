package me.mykindos.betterpvp.core.effects.listeners.effects;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectContext;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.types.negative.PinEffect;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Zombie;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.attribute.AttributeInstanceMock;
import org.mockbukkit.mockbukkit.entity.LivingEntityMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A pinned player takes no knockback, sees how many jumps are left to escape, and breaks free after that many jumps,
 * when they can move and jump normally again.
 */
class PinTest {

    private final PinEffect pin = (PinEffect) EffectTypes.PIN;
    private final EffectManager effects = mock(EffectManager.class);
    private final EffectContext context = mock(EffectContext.class);
    private ServerMock server;
    private WorldMock world;
    private Watcher pinned;
    private Effect effect;
    private PinListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("arena");
        pinned = new Watcher(server);
        server.addPlayer(pinned);
        pinned.teleport(new Location(world, 0.5, 64, 0.5));
        effect = new Effect(pinned.getUniqueId().toString(), null, pin, "Pin", 3, 10_000, false, true, null);
        when(effects.getEffect(any(), any())).thenReturn(Optional.empty());
        when(effects.getEffect(pinned, EffectTypes.PIN)).thenReturn(Optional.of(effect));
        pin.getInteractionsLeft().clear();
        listener = new PinListener(effects);
    }

    @AfterEach
    void tearDown() {
        pin.getInteractionsLeft().clear();
        MockBukkit.unmock();
    }

    @Test
    void aPinnedPlayerTakesNoKnockbackButOtherPushesStill() {
        final CustomEntityVelocityEvent knockback = velocity(pinned, VelocityType.KNOCKBACK);
        final CustomEntityVelocityEvent pulled = velocity(pinned, VelocityType.CUSTOM);
        final CustomEntityVelocityEvent free = velocity(server.addPlayer(), VelocityType.KNOCKBACK);

        listener.onVelocity(knockback);
        listener.onVelocity(pulled);
        listener.onVelocity(free);

        assertTrue(knockback.isCancelled());
        assertFalse(pulled.isCancelled());
        assertFalse(free.isCancelled());
    }

    @Test
    void eachJumpBringsThePlayerCloserToBreakingFree() {
        pin.getInteractionsLeft().put(pinned.getUniqueId(), 3);

        listener.onJump(jump(pinned));
        listener.onJump(jump(pinned));

        assertEquals(1, pin.getInteractionsLeft().get(pinned.getUniqueId()));
        verify(effects, never()).removeEffect(any(), any(), anyString(), anyBoolean());

        listener.onJump(jump(pinned));

        assertNull(pin.getInteractionsLeft().get(pinned.getUniqueId()));
        verify(effects).removeEffect(pinned, EffectTypes.PIN, "Pin", true);
    }

    @Test
    void aJumpWithNoCountLeftFreesThePlayerAtOnce() {
        listener.onJump(jump(pinned));

        verify(effects).removeEffect(pinned, EffectTypes.PIN, "Pin", true);
    }

    @Test
    void jumpingWhileNotPinnedDoesNothing() {
        final PlayerMock free = server.addPlayer();

        listener.onJump(jump(free));

        verify(effects, never()).removeEffect(any(), any(), anyString(), anyBoolean());
    }

    @Test
    void aPinnedPlayerIsToldHowManyJumpsAreLeft() {
        pin.getInteractionsLeft().put(pinned.getUniqueId(), 2);

        pin.onTick(pinned, effect, context);

        assertTrue(pin.getInteractionsLeft().containsKey(pinned.getUniqueId()));
        assertEquals("Jump 2 times to escape!",
                PlainTextComponentSerializer.plainText().serialize(pinned.shown.subtitle()));
    }

    @Test
    void aPinWithNoJumpsLeftOrOnAMobIsForgotten() {
        final Zombie zombie = world.spawn(new Location(world, 3, 64, 3), Zombie.class);
        pin.getInteractionsLeft().put(zombie.getUniqueId(), 2);

        pin.onTick(pinned, effect, context);
        pin.onTick(zombie, effect, context);

        assertTrue(pin.getInteractionsLeft().isEmpty());
        assertNull(pinned.shown);
    }

    @Test
    void breakingFreeRestoresJumpingAndWalking() {
        giveAttribute(pinned, Attribute.JUMP_STRENGTH, 0.1);
        giveAttribute(pinned, Attribute.MOVEMENT_SPEED, 0);

        pin.onExpire(pinned, effect, true, context);

        assertEquals(pinned.getAttribute(Attribute.JUMP_STRENGTH).getDefaultValue(),
                pinned.getAttribute(Attribute.JUMP_STRENGTH).getBaseValue());
        assertEquals(0.1, pinned.getAttribute(Attribute.MOVEMENT_SPEED).getBaseValue());
    }

    @Test
    void pinIsAHarmfulEffectNamedForItsJumps() {
        assertEquals("Pin", pin.getName());
        assertTrue(pin.isNegative());
        assertEquals(PotionEffectType.BAD_OMEN, pin.getVanillaPotionType());
        assertEquals("<white>Pin</white> immobilizes the target until they jump 4 times.", pin.getDescription(4));
        assertEquals("<white>Pin</white> immobilizes the target until they jump a certain amount of times.",
                pin.getGenericDescription());
        assertEquals("core.effect.pin.generic",
                ((TranslatableComponent) pin.getGenericDescriptionComponent()).key());
    }

    /** A player that keeps the last title shown to it, which MockBukkit's players don't. */
    private static final class Watcher extends PlayerMock {

        private Title shown;

        private Watcher(ServerMock server) {
            super(server, "Pinned", UUID.randomUUID());
        }

        @Override
        public void showTitle(@NotNull Title title) {
            shown = title;
        }
    }

    private static CustomEntityVelocityEvent velocity(PlayerMock target, VelocityType type) {
        return new CustomEntityVelocityEvent(target, null, type, new Vector(1, 0, 0));
    }

    private static PlayerJumpEvent jump(PlayerMock player) {
        return new PlayerJumpEvent(player, player.getLocation(), player.getLocation().add(0, 1, 0));
    }

    // MockBukkit's players lack some attributes, so a test sets the one the effect changes
    @SuppressWarnings("unchecked")
    private static void giveAttribute(PlayerMock player, Attribute attribute, double base) {
        try {
            final Field field = LivingEntityMock.class.getDeclaredField("attributes");
            field.setAccessible(true);
            ((Map<Attribute, AttributeInstanceMock>) field.get(player))
                    .put(attribute, new AttributeInstanceMock(attribute, base));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
