package me.mykindos.betterpvp.core.interaction.source;

import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Keeps one stable chain per actor and slot for an {@link ActorChainProvider}.
 * <p>
 * Each chain is stored with a <i>signature</i>: a value that equals another exactly when the two chains would be built
 * the same, for example the skill in the slot and the interaction that runs it. Asking again with an equal signature
 * returns the same instance, so running state (keyed by chain id) survives. A different signature builds a new chain
 * and <b>retires</b> the old one: anything it had running is cancelled and its state removed, so a node swapped
 * mid-use (an augment override applied during a channel) never leaves a channel ticking on a chain no one routes to.
 *
 * @param <S> the slot type, for example a skill type
 */
public final class ActorChainCache<S> {

    private record Entry(@NotNull Object signature, @NotNull InteractionChain chain) {
    }

    private final ActiveInteractionTracker tracker;
    private final Map<UUID, Map<S, Entry>> chains = new ConcurrentHashMap<>();

    /**
     * @param tracker core's tracker (from {@code CoreServices}), which cancels a retired chain's running interactions
     */
    public ActorChainCache(@NotNull ActiveInteractionTracker tracker) {
        this.tracker = tracker;
    }

    /**
     * The actor's chain for a slot, built only when the signature changed.
     *
     * @param actorId   the actor
     * @param slot      the slot
     * @param signature what the chain is built from; null means the slot has no chain, and retires any it had
     * @param builder   builds the chain for this signature
     * @return the chain, or empty if the signature is null
     */
    public @NotNull Optional<InteractionChain> get(@NotNull UUID actorId, @NotNull S slot, @Nullable Object signature,
                                                   @NotNull Supplier<@NotNull InteractionChain> builder) {
        if (signature == null) {
            remove(actorId, slot);
            return Optional.empty();
        }

        final Map<S, Entry> actorChains = chains.computeIfAbsent(actorId, id -> new ConcurrentHashMap<>());
        final Entry cached = actorChains.get(slot);
        if (cached != null && Objects.equals(cached.signature(), signature)) {
            return Optional.of(cached.chain());
        }

        final InteractionChain chain = builder.get();
        actorChains.put(slot, new Entry(signature, chain));
        if (cached != null) {
            retire(actorId, cached.chain());
        }
        return Optional.of(chain);
    }

    /**
     * The chain cached for a slot, without building one.
     */
    public @NotNull Optional<InteractionChain> peek(@NotNull UUID actorId, @NotNull S slot) {
        final Map<S, Entry> actorChains = chains.get(actorId);
        final Entry entry = actorChains == null ? null : actorChains.get(slot);
        return entry == null ? Optional.empty() : Optional.of(entry.chain());
    }

    /**
     * Drop and retire the actor's chain for one slot.
     */
    public void remove(@NotNull UUID actorId, @NotNull S slot) {
        final Map<S, Entry> actorChains = chains.get(actorId);
        if (actorChains == null) {
            return;
        }
        final Entry removed = actorChains.remove(slot);
        if (removed != null) {
            retire(actorId, removed.chain());
        }
    }

    /**
     * Drop and retire every chain the actor has, for example when their whole loadout is gone.
     */
    public void removeAll(@NotNull UUID actorId) {
        final Map<S, Entry> removed = chains.remove(actorId);
        if (removed != null) {
            removed.values().forEach(entry -> retire(actorId, entry.chain()));
        }
    }

    /**
     * Drop the actor's chains without cancelling anything, for an actor who has left (core already removed their
     * running interactions and state).
     */
    public void forget(@NotNull UUID actorId) {
        chains.remove(actorId);
    }

    private void retire(@NotNull UUID actorId, @NotNull InteractionChain chain) {
        tracker.cancelChain(actorId, chain);
    }
}
