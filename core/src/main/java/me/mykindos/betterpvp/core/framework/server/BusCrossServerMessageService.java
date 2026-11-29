package me.mykindos.betterpvp.core.framework.server;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.server.events.ServerMessageReceivedEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Carries {@link ServerMessage}s on the {@link MessageBus}, so every server, this one included, hears each one as a
 * {@link ServerMessageReceivedEvent}.
 */
@Singleton
@BPvPListener
@CustomLog
public class BusCrossServerMessageService implements CrossServerMessageService, Listener {

    static final String TOPIC = "server.message";
    static final String CHANNEL = "channel";
    static final String MESSAGE = "message";
    static final String METADATA_PREFIX = "meta.";

    private final Core core;
    private final MessageBus bus;
    private final NetworkRoster roster;

    @Inject
    public BusCrossServerMessageService(@NotNull Core core, @NotNull MessageBus bus, @NotNull NetworkRoster roster) {
        this.core = core;
        this.bus = bus;
        this.roster = roster;
    }

    @EventHandler
    public void onServerStart(@NotNull ServerStartEvent event) {
        bus.subscribe(TOPIC, message -> UtilServer.callEventAsync(core,
                new ServerMessageReceivedEvent("BetterPvP", fromBus(message))));
    }

    @Override
    public void broadcast(@NotNull ServerMessage message) {
        bus.publish(BusMessage.of(TOPIC, toBus(message)));
    }

    @Override
    public @NotNull CompletableFuture<Boolean> isPlayerOnline(String playerName) {
        if (playerName == null || playerName.isBlank()) {
            return CompletableFuture.completedFuture(false);
        }
        return roster.online()
                .thenApply(online -> online.stream().anyMatch(player -> player.getName().equalsIgnoreCase(playerName)))
                .exceptionally(failure -> {
                    log.warn("Could not ask the network whether {} is online", playerName, failure).submit();
                    return false;
                });
    }

    static @NotNull Map<String, String> toBus(@NotNull ServerMessage message) {
        final Map<String, String> payload = new HashMap<>();
        if (message.getChannel() != null) {
            payload.put(CHANNEL, message.getChannel());
        }
        if (message.getMessage() != null) {
            payload.put(MESSAGE, message.getMessage());
        }
        if (message.getMetadata() != null) {
            message.getMetadata().forEach((key, value) -> {
                if (value != null) {
                    payload.put(METADATA_PREFIX + key, value);
                }
            });
        }
        return payload;
    }

    static @NotNull ServerMessage fromBus(@NotNull BusMessage message) {
        final HashMap<String, String> metadata = new HashMap<>();
        message.getPayload().forEach((key, value) -> {
            if (key.startsWith(METADATA_PREFIX)) {
                metadata.put(key.substring(METADATA_PREFIX.length()), value);
            }
        });
        return ServerMessage.builder()
                .channel(message.get(CHANNEL).orElse(null))
                .server(message.getOrigin())
                .message(message.get(MESSAGE).orElse(null))
                .metadata(metadata)
                .build();
    }
}
