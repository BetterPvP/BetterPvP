package me.mykindos.betterpvp.core.effects.listeners.effects;

import me.mykindos.betterpvp.core.combat.events.EntityCanHurtEntityEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Item;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A frozen player can't move, drop or pick up items, interact, hurt anything or be hurt. Turning on the spot is
 * still allowed, and everyone else is left alone.
 */
class FrozenListenerTest {

    private final EffectManager effects = mock(EffectManager.class);
    private ServerMock server;
    private WorldMock world;
    private PlayerMock frozen;
    private PlayerMock other;
    private FrozenListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("ice");
        frozen = server.addPlayer();
        other = server.addPlayer();
        frozen.teleport(new Location(world, 0.5, 64, 0.5));
        other.teleport(new Location(world, 3.5, 64, 0.5));
        when(effects.hasEffect(any(), any(EffectType.class))).thenReturn(false);
        when(effects.hasEffect(frozen, EffectTypes.FROZEN)).thenReturn(true);
        listener = new FrozenListener(effects);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aFrozenPlayerCannotMoveButMayLookAround() {
        final Location here = frozen.getLocation();
        final Location turned = here.clone();
        turned.setYaw(120);

        final PlayerMoveEvent step = new PlayerMoveEvent(frozen, here, here.clone().add(0.1, 0, 0));
        final PlayerMoveEvent look = new PlayerMoveEvent(frozen, here, turned);
        final PlayerMoveEvent free = new PlayerMoveEvent(other, other.getLocation(),
                other.getLocation().add(1, 0, 0));
        listener.onMove(step);
        listener.onMove(look);
        listener.onMove(free);

        assertTrue(step.isCancelled());
        assertFalse(look.isCancelled());
        assertFalse(free.isCancelled());
    }

    @Test
    void aFrozenPlayerCannotDropOrPickUpItems() {
        final Item item = world.dropItem(frozen.getLocation(), new ItemStack(Material.STONE));

        final PlayerDropItemEvent drop = new PlayerDropItemEvent(frozen, item);
        final PlayerAttemptPickupItemEvent pickup = new PlayerAttemptPickupItemEvent(frozen, item, 0);
        final PlayerDropItemEvent otherDrop = new PlayerDropItemEvent(other, item);
        final PlayerAttemptPickupItemEvent alreadyCancelled = new PlayerAttemptPickupItemEvent(other, item, 0);
        alreadyCancelled.setCancelled(true);
        listener.onDropItem(drop);
        listener.onPickupItem(pickup);
        listener.onDropItem(otherDrop);
        listener.onPickupItem(alreadyCancelled);

        assertTrue(drop.isCancelled());
        assertTrue(pickup.isCancelled());
        assertFalse(otherDrop.isCancelled());
    }

    @Test
    void aFrozenPlayerCannotInteractAndIsTold() {
        final PlayerInteractEvent click = interact(frozen);
        final PlayerInteractEvent otherClick = interact(other);

        listener.onInteractEvent(click);
        listener.onInteractEvent(otherClick);

        assertEquals(Event.Result.DENY, click.useInteractedBlock());
        assertEquals(Event.Result.DENY, click.useItemInHand());
        assertNotNull(frozen.nextComponentMessage());
        assertEquals(Event.Result.DEFAULT, otherClick.useItemInHand());
    }

    @Test
    void anInteractionAlreadyDeniedIsLeftAlone() {
        final PlayerInteractEvent denied = interact(frozen);
        denied.setUseInteractedBlock(Event.Result.DENY);
        denied.setUseItemInHand(Event.Result.DENY);

        listener.onInteractEvent(denied);

        assertNull(frozen.nextComponentMessage());
    }

    @Test
    void aFrozenPlayerTakesNoDamage() {
        final EntityDamageEvent fall = damage(frozen);
        final EntityDamageEvent otherFall = damage(other);

        listener.entityDamageEvent(fall);
        listener.entityDamageEvent(otherFall);

        assertTrue(fall.isCancelled());
        assertFalse(otherFall.isCancelled());
    }

    @Test
    void hittingAFrozenPlayerIsRefusedAndTheAttackerTold() {
        final EntityDamageByEntityEvent hit = hit(other, frozen);

        listener.entDamage(hit);

        assertTrue(hit.isCancelled());
        assertNotNull(other.nextComponentMessage());
    }

    @Test
    void aFrozenPlayerCannotHitAnything() {
        final EntityDamageByEntityEvent hit = hit(frozen, other);
        final EntityDamageByEntityEvent fair = hit(other, server.addPlayer());

        listener.entDamage(hit);
        listener.entDamage(fair);

        assertTrue(hit.isCancelled());
        assertNotNull(frozen.nextComponentMessage());
        assertFalse(fair.isCancelled());
    }

    @Test
    void neitherSideOfAFrozenPairCanHurtTheOther() {
        final EntityCanHurtEntityEvent onFrozen = new EntityCanHurtEntityEvent(other, frozen);
        final EntityCanHurtEntityEvent byFrozen = new EntityCanHurtEntityEvent(frozen, other);
        final EntityCanHurtEntityEvent fair = new EntityCanHurtEntityEvent(other, server.addPlayer());

        listener.onCanHurt(onFrozen);
        listener.onCanHurt(byFrozen);
        listener.onCanHurt(fair);

        assertEquals(Event.Result.DENY, onFrozen.getResult());
        assertEquals(Event.Result.DENY, byFrozen.getResult());
        assertEquals(Event.Result.ALLOW, fair.getResult());
    }

    private PlayerInteractEvent interact(PlayerMock player) {
        return new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, new ItemStack(Material.STICK), null, null);
    }

    private static EntityDamageEvent damage(PlayerMock player) {
        return new EntityDamageEvent(player, EntityDamageEvent.DamageCause.FALL, mock(DamageSource.class), 2);
    }

    private static EntityDamageByEntityEvent hit(PlayerMock damager, PlayerMock damagee) {
        return new EntityDamageByEntityEvent(damager, damagee, EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                mock(DamageSource.class), 2);
    }
}
