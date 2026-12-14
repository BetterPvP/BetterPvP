package me.mykindos.betterpvp.core.interaction.state;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.function.UnaryOperator;

/**
 * State that belongs to one actor and outlives a single interaction execution: marks, stacks, "last hit" and the
 * like. Chain and execution data in {@code InteractionContext} die with the chain; this does not.
 * <p>
 * Values are stored per actor under an {@link ActorKey}. An entry may carry an expiry, after which it reads as absent,
 * so marks and stacks lapse without a tick loop. An actor's entries are dropped when the actor quits or dies (except
 * keys made with {@link ActorKey#keptOnDeath}, which last until they quit), so interactions write no cleanup code of
 * their own.
 */
@Singleton
public class ActorStateStore implements Listener {

    private record Entry(Object value, long expiresAt) {

        static final long NEVER = Long.MAX_VALUE;

        boolean expired(long now) {
            return now >= expiresAt;
        }
    }

    private final Map<UUID, Map<ActorKey<?>, Entry>> states = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    @Inject
    ActorStateStore() {
        this(System::currentTimeMillis);
    }

    ActorStateStore(@NotNull LongSupplier clock) {
        this.clock = clock;
    }

    /**
     * Store a value for the actor that lasts until the actor quits or dies.
     */
    public <T> void set(@NotNull InteractionActor actor, @NotNull ActorKey<T> key, @NotNull T value) {
        set(actor.getUniqueId(), key, value);
    }

    /**
     * Store a value for the actor that reads as absent once {@code lifetime} has passed.
     */
    public <T> void set(@NotNull InteractionActor actor, @NotNull ActorKey<T> key, @NotNull T value,
                        @NotNull Duration lifetime) {
        set(actor.getUniqueId(), key, value, lifetime);
    }

    public <T> void set(@NotNull UUID actorId, @NotNull ActorKey<T> key, @NotNull T value) {
        put(actorId, key, new Entry(value, Entry.NEVER));
    }

    public <T> void set(@NotNull UUID actorId, @NotNull ActorKey<T> key, @NotNull T value,
                        @NotNull Duration lifetime) {
        put(actorId, key, new Entry(value, clock.getAsLong() + lifetime.toMillis()));
    }

    /**
     * Get the actor's value for the key, or empty if none is stored or it has expired.
     */
    public <T> Optional<T> get(@NotNull InteractionActor actor, @NotNull ActorKey<T> key) {
        return get(actor.getUniqueId(), key);
    }

    @SuppressWarnings("unchecked")
    public <T> Optional<T> get(@NotNull UUID actorId, @NotNull ActorKey<T> key) {
        final Map<ActorKey<?>, Entry> actorStates = states.get(actorId);
        if (actorStates == null) {
            return Optional.empty();
        }
        final Entry entry = actorStates.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expired(clock.getAsLong())) {
            actorStates.remove(key, entry);
            return Optional.empty();
        }
        return Optional.of((T) entry.value());
    }

    public <T> T getOrDefault(@NotNull InteractionActor actor, @NotNull ActorKey<T> key, @NotNull T fallback) {
        return get(actor, key).orElse(fallback);
    }

    @Nullable
    public <T> T getOrNull(@NotNull InteractionActor actor, @NotNull ActorKey<T> key) {
        return get(actor, key).orElse(null);
    }

    public boolean has(@NotNull InteractionActor actor, @NotNull ActorKey<?> key) {
        return get(actor.getUniqueId(), key).isPresent();
    }

    /**
     * Replace the actor's value for the key with {@code update} applied to the current value (or {@code initial} when
     * there is none). The entry keeps no expiry.
     *
     * @return the new value
     */
    public <T> T update(@NotNull InteractionActor actor, @NotNull ActorKey<T> key, @NotNull T initial,
                        @NotNull UnaryOperator<T> update) {
        final T next = update.apply(get(actor, key).orElse(initial));
        set(actor, key, next);
        return next;
    }

    /**
     * Remove the actor's value for the key.
     *
     * @return the removed value, or empty if there was none or it had expired
     */
    public <T> Optional<T> remove(@NotNull InteractionActor actor, @NotNull ActorKey<T> key) {
        return remove(actor.getUniqueId(), key);
    }

    public <T> Optional<T> remove(@NotNull UUID actorId, @NotNull ActorKey<T> key) {
        final Optional<T> current = get(actorId, key);
        final Map<ActorKey<?>, Entry> actorStates = states.get(actorId);
        if (actorStates != null) {
            actorStates.remove(key);
        }
        return current;
    }

    /**
     * Drop every value stored for the actor.
     */
    public void removeActor(@NotNull UUID actorId) {
        states.remove(actorId);
    }

    /**
     * Whether anything is stored for the actor, counting only entries that have not expired.
     */
    public boolean isEmpty(@NotNull UUID actorId) {
        final Map<ActorKey<?>, Entry> actorStates = states.get(actorId);
        if (actorStates == null) {
            return true;
        }
        final long now = clock.getAsLong();
        return actorStates.values().stream().allMatch(entry -> entry.expired(now));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        removeActor(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        if (event.isCancelled()) {
            return;
        }
        final Map<ActorKey<?>, Entry> actorStates = states.get(event.getEntity().getUniqueId());
        if (actorStates != null) {
            actorStates.keySet().removeIf(key -> !key.isKeptOnDeath());
        }
    }

    /**
     * Drop expired entries, so state that is never read again doesn't pile up for players who stay online.
     */
    @UpdateEvent(delay = 1000)
    public void purgeExpired() {
        final long now = clock.getAsLong();
        states.values().forEach(actorStates -> actorStates.values().removeIf(entry -> entry.expired(now)));
        states.values().removeIf(Map::isEmpty);
    }

    private void put(UUID actorId, ActorKey<?> key, Entry entry) {
        states.computeIfAbsent(actorId, id -> new ConcurrentHashMap<>()).put(key, entry);
    }
}
