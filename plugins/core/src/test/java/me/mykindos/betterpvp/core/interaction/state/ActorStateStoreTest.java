package me.mykindos.betterpvp.core.interaction.state;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * State kept for one actor beyond a single execution is dropped when the actor quits or dies, and lapses once its
 * expiry passes. That it carries over between executions is covered by {@code ActorStateAcrossExecutionsTest}.
 */
class ActorStateStoreTest {

    private static final ActorKey<Integer> HITS = ActorKey.of("test:hits");
    private static final ActorKey<String> MARK = ActorKey.of("test:mark");

    private final AtomicLong now = new AtomicLong(1_000);
    private final ActorStateStore store = new ActorStateStore(now::get);
    @Test
    void quittingEmptiesTheActorsScopeAndNoOneElses() {
        final Player quitter = player();
        final UUID other = UUID.randomUUID();
        store.set(quitter.getUniqueId(), HITS, 3);
        store.set(quitter.getUniqueId(), MARK, "marked", Duration.ofSeconds(10));
        store.set(other, HITS, 1);

        final PlayerQuitEvent event = mock(PlayerQuitEvent.class);
        when(event.getPlayer()).thenReturn(quitter);
        store.onQuit(event);

        assertTrue(store.isEmpty(quitter.getUniqueId()));
        assertEquals(Optional.of(1), store.get(other, HITS));
    }

    @Test
    void dyingEmptiesTheActorsScope() {
        final Player player = player();
        store.set(player.getUniqueId(), HITS, 3);

        final PlayerDeathEvent event = mock(PlayerDeathEvent.class);
        when(event.getEntity()).thenReturn(player);
        store.onDeath(event);

        assertTrue(store.isEmpty(player.getUniqueId()));
    }

    @Test
    void stateMarkedKeptOnDeathOutlivesDeathButNotQuitting() {
        final ActorKey<Integer> charges = ActorKey.keptOnDeath("test:charges");
        final Player player = player();
        store.set(player.getUniqueId(), HITS, 3);
        store.set(player.getUniqueId(), charges, 2);

        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(player);
        store.onDeath(death);

        assertEquals(Optional.empty(), store.get(player.getUniqueId(), HITS));
        assertEquals(Optional.of(2), store.get(player.getUniqueId(), charges));

        final PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(player);
        store.onQuit(quit);
        assertTrue(store.isEmpty(player.getUniqueId()));
    }

    @Test
    void removingOneEntryLeavesTheRest() {
        final UUID actor = UUID.randomUUID();
        store.set(actor, HITS, 3);
        store.set(actor, MARK, "marked");

        store.remove(actor, MARK);

        assertEquals(Optional.empty(), store.get(actor, MARK));
        assertEquals(Optional.of(3), store.get(actor, HITS));
    }

    @Test
    void aMobDyingEmptiesItsScopeToo() {
        final LivingEntity mob = entity();
        store.set(mob.getUniqueId(), HITS, 3);

        final EntityDeathEvent event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn(mob);
        store.onDeath(event);

        assertTrue(store.isEmpty(mob.getUniqueId()));
    }

    @Test
    void aCancelledDeathKeepsTheScope() {
        final LivingEntity mob = entity();
        store.set(mob.getUniqueId(), HITS, 3);

        final EntityDeathEvent event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn(mob);
        when(event.isCancelled()).thenReturn(true);
        store.onDeath(event);

        assertEquals(Optional.of(3), store.get(mob.getUniqueId(), HITS));
    }

    @Test
    void anEntryReadsAsAbsentOnceItsExpiryHasPassed() {
        final UUID actor = UUID.randomUUID();
        store.set(actor, MARK, "marked", Duration.ofMillis(500));
        store.set(actor, HITS, 2);

        now.addAndGet(499);
        assertEquals(Optional.of("marked"), store.get(actor, MARK), "still there just before it expires");

        now.addAndGet(1);
        assertEquals(Optional.empty(), store.get(actor, MARK));
        assertEquals(Optional.of(2), store.get(actor, HITS), "an entry without expiry stays");
    }

    @Test
    void settingAgainRestartsTheExpiry() {
        final UUID actor = UUID.randomUUID();
        store.set(actor, MARK, "first", Duration.ofMillis(500));
        now.addAndGet(400);
        store.set(actor, MARK, "second", Duration.ofMillis(500));
        now.addAndGet(400);

        assertEquals(Optional.of("second"), store.get(actor, MARK));
    }

    @Test
    void purgingDropsOnlyExpiredEntries() {
        final UUID expiring = UUID.randomUUID();
        final UUID lasting = UUID.randomUUID();
        store.set(expiring, MARK, "marked", Duration.ofMillis(10));
        store.set(lasting, HITS, 1);

        now.addAndGet(10);
        store.purgeExpired();

        assertTrue(store.isEmpty(expiring));
        assertFalse(store.isEmpty(lasting));
    }

    private static LivingEntity entity() {
        final LivingEntity entity = mock(LivingEntity.class);
        when(entity.getUniqueId()).thenReturn(UUID.randomUUID());
        when(entity.isValid()).thenReturn(true);
        return entity;
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        return player;
    }
}
