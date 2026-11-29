package me.mykindos.betterpvp.core.client.network;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Tells other servers that a player's stored record changed, after the change is committed.
 * <p>
 * A note names the player and the part that changed and never carries the data. A server holding that player reads it
 * again from the database, so a lost note only delays the change until the player is next loaded.
 */
@Singleton
public class PlayerChanges {

    static final String TOPIC = "player.changed";

    private final Supplier<MessageBus> bus;
    private final Supplier<String> self;

    @Inject
    public PlayerChanges(@NotNull NetworkLayer network) {
        this(network::bus, () -> Core.getCurrentRealm().getServer().getName());
    }

    public PlayerChanges(@NotNull Supplier<MessageBus> bus, @NotNull Supplier<String> self) {
        this.bus = bus;
        this.self = self;
    }

    /** Call once the change is in the database. */
    public void announce(@NotNull UUID player, @NotNull PlayerChange change) {
        final MessageBus target = bus.get();
        if (target.isAvailable()) {
            target.publish(BusMessage.of(TOPIC, Map.of("player", player.toString(), "what", change.name())));
        }
    }

    /** Hands every change another server announces to {@code handler}, off the main thread. */
    public void listen(@NotNull BiConsumer<UUID, PlayerChange> handler) {
        bus.get().subscribe(TOPIC, message -> {
            if (self.get().equals(message.getOrigin())) {
                return;
            }
            final UUID player;
            final PlayerChange change;
            try {
                player = UUID.fromString(message.getOrDefault("player", ""));
                change = PlayerChange.valueOf(message.getOrDefault("what", ""));
            } catch (IllegalArgumentException malformed) {
                return;
            }
            handler.accept(player, change);
        });
    }
}
