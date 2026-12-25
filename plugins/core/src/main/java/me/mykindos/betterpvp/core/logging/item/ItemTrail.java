package me.mykindos.betterpvp.core.logging.item;

import com.google.common.base.Preconditions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDItem;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.server.Realm;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Records where each unique item goes, in {@code item_events}. A step is queued from any thread and stored with the
 * others every few seconds off the main thread, so recording one never waits on the database.
 * <pre>{@code itemTrail.step(ItemAction.DROP, item).by(player).at(location).record();}</pre>
 */
@Singleton
@CustomLog
public class ItemTrail {

    private final ItemEventRepository repository;
    private final ItemRegistry registry;
    private final Queue<ItemEvent> pending = new ConcurrentLinkedQueue<>();

    @Inject
    ItemTrail(ItemEventRepository repository, ItemRegistry registry) {
        this.repository = repository;
        this.registry = registry;
    }

    /** Starts a step of {@code item}'s trail. Nothing is kept until {@link Step#record()}. */
    public Step step(@NotNull ItemAction action, @NotNull UUIDItem item) {
        return new Step(action, item.getUuid(), item.getIdentifier());
    }

    /**
     * Starts a step of {@code item}'s trail. Nothing is kept until {@link Step#record()}.
     *
     * @throws IllegalArgumentException if the item has no id, or no key to name it by
     */
    public Step step(@NotNull ItemAction action, @NotNull ItemInstance item) {
        final UUID id = item.getComponent(UUIDProperty.class).map(UUIDProperty::getUniqueId).orElse(null);
        Preconditions.checkArgument(id != null, "Item does not have a UUIDProperty");
        final NamespacedKey key = registry.getKey(item.getBaseItem());
        Preconditions.checkArgument(key != null, "Steps cannot be recorded for items without a key");
        return new Step(action, id, key.asString());
    }

    /** Stores the steps recorded so far. Blocks on the database, so it runs off the main thread. */
    @UpdateEvent(delay = 5000, isAsync = true)
    public void flush() {
        final List<ItemEvent> batch = new ArrayList<>();
        for (ItemEvent event = pending.poll(); event != null; event = pending.poll()) {
            batch.add(event);
        }
        if (batch.isEmpty()) {
            return;
        }
        try {
            repository.insert(batch);
        } catch (Exception ex) {
            log.error("Failed to store {} item trail steps", batch.size(), ex).submit();
        }
    }

    /** A step being described. Each method fills in one part, and {@link #record()} queues it. */
    public final class Step {

        private final ItemAction action;
        private final UUID item;
        private final String itemKey;
        private @Nullable UUID player;
        private @Nullable UUID otherPlayer;
        private @Nullable String world;
        private @Nullable Integer x;
        private @Nullable Integer y;
        private @Nullable Integer z;
        private @Nullable String container;
        private @Nullable String detail;

        private Step(ItemAction action, UUID item, String itemKey) {
            this.action = action;
            this.item = item;
            this.itemKey = itemKey;
        }

        /** Who took the step: the holder, storer, buyer or staff member. A non-player entity leaves it empty. */
        public Step by(@Nullable Entity entity) {
            this.player = entity instanceof Player ? entity.getUniqueId() : null;
            return this;
        }

        /** Who took the step, by id, for a player who may be offline, such as an auction's buyer. */
        public Step by(@Nullable UUID player) {
            this.player = player;
            return this;
        }

        /** Who it was done to: the target of an invsee, clear or give, or the holder's killer. */
        public Step to(@Nullable Entity entity) {
            return to(entity == null ? null : entity.getUniqueId());
        }

        /** Who it was done to, by id, for a player who may be offline. */
        public Step to(@Nullable UUID player) {
            this.otherPlayer = player;
            return this;
        }

        /** Where it happened, to the block. */
        public Step at(@Nullable Location location) {
            if (location != null) {
                this.world = location.getWorld() == null ? null : location.getWorld().getName();
                this.x = location.getBlockX();
                this.y = location.getBlockY();
                this.z = location.getBlockZ();
            }
            return this;
        }

        /** The container or block involved, such as {@code CHEST}. */
        public Step container(@Nullable String type) {
            this.container = type;
            return this;
        }

        /** What this action adds: a loot source, a price, a hopper's destination or a kill's contributors. */
        public Step detail(@Nullable String detail) {
            this.detail = detail;
            return this;
        }

        /** Queues the step, to be stored within a few seconds. */
        public void record() {
            final Realm realm = Core.getCurrentRealm();
            pending.add(new ItemEvent(Instant.now(), realm.getId(), item, itemKey, action, player, otherPlayer,
                    realm.getServer().getName(), world, x, y, z, container, detail));
        }
    }
}
