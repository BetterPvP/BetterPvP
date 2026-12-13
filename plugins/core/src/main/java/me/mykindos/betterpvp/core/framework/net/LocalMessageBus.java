package me.mykindos.betterpvp.core.framework.net;

import lombok.CustomLog;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A {@link MessageBus} for a server that is the whole network. Every message reaches this server's own handlers and
 * nobody else, on one thread of its own so handlers stay off the main thread and in the order they were sent.
 */
@CustomLog
public class LocalMessageBus implements MessageBus {

    private final Supplier<String> serverName;
    private final ExecutorService delivery = Executors.newSingleThreadExecutor(runnable -> {
        final Thread thread = new Thread(runnable, "bpvp-local-bus");
        thread.setDaemon(true);
        return thread;
    });

    private final Map<String, List<Consumer<BusMessage>>> subscribers = new ConcurrentHashMap<>();
    private final Map<String, List<Function<BusMessage, Optional<BusMessage>>>> responders = new ConcurrentHashMap<>();

    public LocalMessageBus(@NotNull Supplier<String> serverName) {
        this.serverName = serverName;
    }

    @Override
    public void publish(@NotNull BusMessage message) {
        final BusMessage sent = stamped(message, null);
        delivery.execute(() -> subscribers.getOrDefault(sent.getTopic(), List.of())
                .forEach(handler -> handle(sent, handler)));
    }

    @Override
    public @NotNull CompletableFuture<List<BusMessage>> request(@NotNull BusMessage message,
                                                                @NotNull Duration timeout) {
        final BusMessage asked = stamped(message, UUID.randomUUID().toString());
        return CompletableFuture.supplyAsync(() -> {
            final List<BusMessage> replies = new ArrayList<>();
            for (Function<BusMessage, Optional<BusMessage>> responder : responders.getOrDefault(asked.getTopic(), List.of())) {
                respond(asked, responder).ifPresent(reply -> replies.add(stamped(reply, asked.getCorrelationId())));
            }
            return List.copyOf(replies);
        }, delivery);
    }

    @Override
    public void subscribe(@NotNull String topic, @NotNull Consumer<BusMessage> handler) {
        subscribers.computeIfAbsent(topic, key -> new CopyOnWriteArrayList<>()).add(handler);
    }

    @Override
    public void unsubscribe(@NotNull String topic, @NotNull Consumer<BusMessage> handler) {
        subscribers.getOrDefault(topic, new ArrayList<>()).remove(handler);
    }

    @Override
    public void answer(@NotNull String topic, @NotNull Function<BusMessage, Optional<BusMessage>> responder) {
        responders.computeIfAbsent(topic, key -> new CopyOnWriteArrayList<>()).add(responder);
    }

    @Override
    public boolean isAvailable() {
        return !delivery.isShutdown();
    }

    @Override
    public void close() {
        delivery.shutdown();
    }

    private void handle(@NotNull BusMessage message, @NotNull Consumer<BusMessage> handler) {
        try {
            handler.accept(message);
        } catch (RuntimeException exception) {
            log.error("Handler for topic '{}' failed", message.getTopic(), exception).submit();
        }
    }

    private @NotNull Optional<BusMessage> respond(@NotNull BusMessage message,
                                                  @NotNull Function<BusMessage, Optional<BusMessage>> responder) {
        try {
            return responder.apply(message);
        } catch (RuntimeException exception) {
            log.error("Responder for topic '{}' failed", message.getTopic(), exception).submit();
            return Optional.empty();
        }
    }

    /** The message as it would arrive from the network: from this server, without the bus's reserved keys. */
    private @NotNull BusMessage stamped(@NotNull BusMessage message, String correlationId) {
        final Map<String, String> payload = new HashMap<>();
        message.getPayload().forEach((key, value) -> {
            if (!key.startsWith(BusMessage.RESERVED_PREFIX) && value != null) {
                payload.put(key, value);
            }
        });
        return BusMessage.builder()
                .topic(message.getTopic())
                .origin(serverName.get())
                .correlationId(correlationId)
                .payload(Map.copyOf(payload))
                .build();
    }
}
