package me.mykindos.betterpvp.core.client.repository;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer.PropertyWrite;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer.StatGain;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.server.Realm;
import org.jetbrains.annotations.Nullable;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * The property writes queued for each player and the flushes that write them, plus the flush of stat gains. A write
 * that fails puts its changes back, so a flush that did not land never passes for one that did.
 */
@CustomLog
final class ClientWrites {

    private final Database database;
    private final TypedConfig<ClientConfig> clientConfig;
    /** Gamer property writes, by player then property. */
    private final AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>>> gamerProperties =
            new AtomicReference<>(new ConcurrentHashMap<>());
    /** Client property writes, by player then property. */
    private final AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>>> clientProperties =
            new AtomicReference<>(new ConcurrentHashMap<>());

    ClientWrites(Database database, TypedConfig<ClientConfig> clientConfig) {
        this.database = database;
        this.clientConfig = clientConfig;
    }

    /** See {@link ClientSQLLayer#saveProperty(Client, String, Object, Long)}. */
    void saveProperty(Client client, String property, Object value, @Nullable Long ceiling) {
        queue(clientProperties, client.getUuid(), property, new PropertyWrite(client.getId(),
                UUID.fromString(client.getUuid()), null, property, value.toString(), ceiling));
    }

    /** See {@link ClientSQLLayer#saveGamerProperty(Gamer, String, Object, Long)}. */
    void saveGamerProperty(Gamer gamer, String property, Object value, @Nullable Long ceiling) {
        queue(gamerProperties, gamer.getUuid(), property, new PropertyWrite(gamer.getId(),
                UUID.fromString(gamer.getUuid()), Core.getCurrentRealm().getId(), property, value.toString(), ceiling));
    }

    /** Client properties of the player written on this server and not yet saved. */
    Set<String> pendingClientProperties(UUID uuid) {
        final ConcurrentHashMap<String, PropertyWrite> pending = clientProperties.get().get(uuid.toString());
        return pending == null ? Set.of() : Set.copyOf(pending.keySet());
    }

    /** Writes the player's queued changes. A write that fails puts its changes back and fails the future. */
    CompletableFuture<Void> flush(UUID uuid, boolean async) {
        final String key = uuid.toString();
        final CompletableFuture<Void> shared = writeTaken(clientProperties, key, clientProperties.get().remove(key), async);
        final CompletableFuture<Void> gamer = writeTaken(gamerProperties, key, gamerProperties.get().remove(key), async);

        return CompletableFuture.allOf(shared, gamer).thenRun(() -> {
            log.info("Updated stats for {}", uuid).submit();
        });
    }

    /** Writes every queued change. Each kind that fails puts its changes back and fails the future. */
    CompletableFuture<Void> flushAll(boolean async) {
        log.info("Beginning to process stat updates").submit();

        final CompletableFuture<Void> gamerFuture = writeAllTaken(gamerProperties, "gamer properties", async);
        final CompletableFuture<Void> sharedFuture = writeAllTaken(clientProperties, "client properties", async);
        return CompletableFuture.allOf(gamerFuture, sharedFuture);
    }

    /** Adds each client's unsaved stat gains to the stored totals, handing them back if the write fails. */
    CompletableFuture<Void> flushStats(Set<Client> clients, Realm realm) {
        final Map<Client, Map<IStat, Long>> taken = new HashMap<>();
        final List<StatGain> gains = new ArrayList<>();
        for (Client client : clients) {
            final Map<IStat, Long> grown = client.getStatContainer().takeUnsaved();
            taken.put(client, grown);
            gains.addAll(statUpdates(client, realm, grown));
        }
        return executeAsTransaction(gains.size(), ctx -> ClientSQLLayer.addStats(ctx, gains), true).whenComplete((ignored, failure) -> {
            if (failure != null) {
                taken.forEach((client, grown) -> client.getStatContainer().giveBack(grown));
            }
        });
    }

    private List<StatGain> statUpdates(Client client, Realm realm, Map<IStat, Long> grown) {
        if (!clientConfig.get().isStatsEnabled()) {
            // Stats persistence is disabled via feature flag. In-memory values are preserved for
            // display but will not be written to the database.
            return List.of();
        }
        final long clientId = client.getStatContainer().getClient().getId();
        return grown.entrySet().stream()
                .filter(entry -> entry.getValue() != 0)
                .map(entry -> new StatGain(clientId, realm.getId(), entry.getKey(), entry.getValue()))
                .toList();
    }

    private static void queue(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>>> queue,
                              String key, String property, PropertyWrite write) {
        queue.updateAndGet(map -> {
            map.computeIfAbsent(key, k -> new ConcurrentHashMap<>()).put(property, write);
            return map;
        });
    }

    private CompletableFuture<Void> writeAllTaken(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>>> queue,
                                                  String kind, boolean async) {
        final ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>> taken = queue.getAndSet(new ConcurrentHashMap<>());
        final List<PropertyWrite> rows = new ArrayList<>();
        taken.forEach((key, value) -> rows.addAll(value.values()));

        return executeAsTransaction(rows.size(), ctx -> ClientSQLLayer.writeProperties(ctx, rows), async).whenComplete((ignored, failure) -> {
            if (failure == null) {
                log.info("Updated {} with {} rows", kind, rows.size()).submit();
            } else {
                taken.forEach((key, value) -> requeue(queue, key, value));
            }
        });
    }

    private CompletableFuture<Void> writeTaken(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>>> queue,
                                               String key, @Nullable ConcurrentHashMap<String, PropertyWrite> taken, boolean async) {
        if (taken == null || taken.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        final List<PropertyWrite> rows = List.copyOf(taken.values());
        return executeAsTransaction(rows.size(), ctx -> ClientSQLLayer.writeProperties(ctx, rows), async).whenComplete((ignored, failure) -> {
            if (failure != null) {
                requeue(queue, key, taken);
            }
        });
    }

    /** Puts changes back after a failed write. A change queued since for the same property is newer, so it is kept. */
    private static void requeue(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>>> queue,
                                String key, Map<String, PropertyWrite> taken) {
        queue.updateAndGet(map -> {
            final ConcurrentHashMap<String, PropertyWrite> queued = map.computeIfAbsent(key, k -> new ConcurrentHashMap<>());
            taken.forEach(queued::putIfAbsent);
            return map;
        });
    }

    /** Runs {@code write} in one transaction. The future fails when the transaction did, so the caller keeps its rows. */
    private CompletableFuture<Void> executeAsTransaction(int rows, Consumer<DSLContext> write, boolean async) {
        if (rows == 0) {
            return CompletableFuture.completedFuture(null);
        }
        try {
            if (async) {
                return database.getAsyncDslContext().executeAsyncVoid(ctx -> ctx.transaction(config -> write.accept(DSL.using(config))))
                        .whenComplete((ignored, ex) -> {
                            if (ex != null) {
                                log.error("Error writing {} rows in one transaction", rows, ex).submit();
                            }
                        });
            }
            database.getDslContext().transaction(config -> write.accept(DSL.using(config)));
            return CompletableFuture.completedFuture(null);
        } catch (Exception ex) {
            log.error("Error writing {} rows in one transaction", rows, ex).submit();
            return CompletableFuture.failedFuture(ex);
        }
    }
}
