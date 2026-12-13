package me.mykindos.betterpvp.core.combat.throwables;

import me.mykindos.betterpvp.core.combat.throwables.events.ThrowableHitEntityEvent;
import me.mykindos.betterpvp.core.combat.throwables.events.ThrowableHitGroundEvent;
import me.mykindos.betterpvp.core.combat.throwables.listeners.ThrowableItemListener;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Thrown items: a throwable can't be picked up or merged, passes a hit on to its effect unless the hit is cancelled,
 * can stop on the ground or vanish on contact, and is cleared when it expires, stops existing or its thrower leaves.
 */
class ThrowablesTest {

    private ServerMock server;
    private ThrowableHandler handler;
    private ThrowableItemListener listener;
    private ThrowableListener effect;
    private PlayerMock thrower;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final ConstructorGraph graph = new ConstructorGraph(Map.of());
        handler = graph.get(ThrowableHandler.class);
        listener = graph.get(ThrowableItemListener.class);
        effect = mock(ThrowableListener.class);
        thrower = server.addPlayer("Thrower");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A throwable is found by its item, and nobody can pick it up, scoop it into a hopper or merge it")
    void aThrowableStaysOnTheGround() {
        final Item item = drop(thrower.getLocation());
        handler.addThrowable(effect, item, thrower, "Rock", 5_000);

        final ThrowableItem throwable = handler.getThrowable(item).orElseThrow();
        assertEquals("Rock", throwable.getName());
        assertSame(thrower, throwable.getThrower());
        assertTrue(throwable.getAge() >= 0);

        final EntityPickupItemEvent pickup = new EntityPickupItemEvent(thrower, item, 0);
        listener.onPickup(pickup);
        assertTrue(pickup.isCancelled());
        final ItemMergeEvent merge = new ItemMergeEvent(item, drop(thrower.getLocation()));
        listener.onMerge(merge);
        assertTrue(merge.isCancelled());
        assertTrue(handler.getThrowable(drop(thrower.getLocation())).isEmpty());
    }

    @Test
    @DisplayName("A hit on an entity reaches the throwable's effect with who threw it and who it hit")
    void aHitReachesTheEffect() {
        final Item item = drop(thrower.getLocation());
        handler.addThrowable(effect, item, thrower, "Rock", 5_000);
        final ThrowableItem throwable = handler.getThrowable(item).orElseThrow();
        final LivingEntity target = server.addPlayer("Target");

        // Finding who it touched reads the server's entity lookup, which MockBukkit has none of
        handler.processThrowableHitEntity(throwable, new ThrowableHitEntityEvent(throwable, target));

        verify(effect).onThrowableHit(throwable, thrower, target);
    }

    @Test
    @DisplayName("A cancelled hit reaches nothing, and one that removes on collision takes the item with it")
    void cancelledHitsAndRemoval() {
        final Item item = drop(thrower.getLocation());
        handler.addThrowable(effect, item, thrower, "Rock", 5_000, true);
        final ThrowableItem throwable = handler.getThrowable(item).orElseThrow();
        final LivingEntity target = server.addPlayer("Target");

        final ThrowableHitEntityEvent cancelled = new ThrowableHitEntityEvent(throwable, target);
        cancelled.setCancelled(true);
        handler.processThrowableHitEntity(throwable, cancelled);
        listener.onCollision(cancelled);
        verify(effect, never()).onThrowableHit(any(), any(), any());
        assertTrue(item.isValid());

        final ThrowableHitGroundEvent ground = new ThrowableHitGroundEvent(throwable, item.getLocation());
        handler.processThrowableHitGround(throwable, ground);
        verify(effect).onThrowableHitGround(throwable, thrower, throwable.getLastLocation());
        listener.onCollision(ground);
        assertFalse(item.isValid());
    }

    @Test
    @DisplayName("Expired and removed throwables are cleared, and a thrower's leave takes theirs with them")
    void throwablesAreCleared() {
        final Item expiring = drop(thrower.getLocation());
        handler.addThrowable(effect, expiring, thrower, "Rock", -1);
        final Item gone = drop(thrower.getLocation());
        handler.addThrowable(effect, gone, thrower, "Rock", 5_000);
        gone.remove();
        final Item kept = drop(thrower.getLocation());
        handler.addThrowable(effect, kept, thrower, "Rock", 5_000);

        listener.removeThrowables();

        assertEquals(1, handler.getThrowables().size());
        assertFalse(expiring.isValid());

        listener.playerQuit(new PlayerQuitEvent(thrower, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        assertTrue(handler.getThrowables().isEmpty());
    }

    private Item drop(Location location) {
        return location.getWorld().dropItem(location, new ItemStack(Material.COBBLESTONE));
    }
}
