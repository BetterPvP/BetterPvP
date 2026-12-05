package me.mykindos.betterpvp.core.client.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.jooq.Routines;
import me.mykindos.betterpvp.core.server.Realm;
import org.jetbrains.annotations.Nullable;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.JSONB;
import org.jooq.Query;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_STAT_TOTALS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GAMER_PROPERTIES;

/**
 * The property writes queued for each player and the flushes that write them, plus the flush of stat gains. A write
 * that fails puts its changes back, so a flush that did not land never passes for one that did.
 */
@CustomLog
@Singleton
public final class ClientWrites {

    private final Database database;
    private final TypedConfig<ClientConfig> clientConfig;
    /** Gamer property writes, by player then property. */
    private final AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> gamerProperties =
            new AtomicReference<>(new ConcurrentHashMap<>());
    /** Client property writes, by player then property. */
    private final AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> clientProperties =
            new AtomicReference<>(new ConcurrentHashMap<>());

    @Inject
    ClientWrites(Database database, TypedConfig<ClientConfig> clientConfig) {
        this.database = database;
        this.clientConfig = clientConfig;
    }

    /**
     * Queues a client property write.
     *
     * @param ceiling the save version above the lease this server holds the player under, so the write is dropped
     *                once a newer owner has fenced the player, or null to write whoever owns them
     */
    void saveProperty(Client client, String property, Object value, @Nullable Long ceiling) {
        final Query query = clientProperty(database.getDslContext(), client.getId(),
                UUID.fromString(client.getUuid()), property, value.toString(), ceiling);
        queue(clientProperties, client.getUuid(), property, query);
    }

    /** Queues a gamer property write, fenced like {@link #saveProperty(Client, String, Object, Long)}. */
    void saveGamerProperty(Gamer gamer, String property, Object value, @Nullable Long ceiling) {
        final Query query = gamerProperty(database.getDslContext(), gamer.getId(),
                UUID.fromString(gamer.getUuid()), Core.getCurrentRealm().getId(), property, value.toString(), ceiling);
        queue(gamerProperties, gamer.getUuid(), property, query);
    }

    /** Client properties of the player written on this server and not yet saved. */
    public Set<String> pendingClientProperties(UUID uuid) {
        return pending(clientProperties, uuid);
    }

    /** Gamer properties of the player written on this server and not yet saved. */
    Set<String> pendingGamerProperties(UUID uuid) {
        return pending(gamerProperties, uuid);
    }

    private static Set<String> pending(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> queue,
                                       UUID uuid) {
        final ConcurrentHashMap<String, Query> pending = queue.get().get(uuid.toString());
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
    public CompletableFuture<Void> flushStats(Set<Client> clients, Realm realm) {
        final Map<Client, Map<IStat, Long>> taken = new HashMap<>();
        final List<Query> statementsToRun = new ArrayList<>();
        for (Client client : clients) {
            final Map<IStat, Long> grown = client.getStatContainer().takeUnsaved();
            taken.put(client, grown);
            statementsToRun.addAll(statUpdates(client, realm, grown));
        }
        return executeAsTransaction(statementsToRun, true).whenComplete((ignored, failure) -> {
            if (failure != null) {
                taken.forEach((client, grown) -> client.getStatContainer().giveBack(grown));
            }
        });
    }

    private List<Query> statUpdates(Client client, Realm realm, Map<IStat, Long> grown) {
        if (!clientConfig.get().isStatsEnabled()) {
            // Stats persistence is disabled via feature flag. In-memory values are preserved for
            // display but will not be written to the database.
            return List.of();
        }
        final long clientId = client.getStatContainer().getClient().getId();
        return grown.entrySet().stream()
                .filter(entry -> entry.getValue() != 0)
                .map(entry -> {
                    log.debug("Saving {}", entry.getKey().getStatType()).submit();
                    return addStat(database.getDslContext(), clientId, realm.getId(), entry.getKey(), entry.getValue());
                })
                .toList();
    }

    static Query clientProperty(DSLContext ctx, long client, UUID player, String property, String value,
                                @Nullable Long ceiling) {
        if (ceiling == null) {
            return ctx.insertInto(CLIENT_PROPERTIES)
                    .set(CLIENT_PROPERTIES.CLIENT, client)
                    .set(CLIENT_PROPERTIES.PROPERTY, property)
                    .set(CLIENT_PROPERTIES.VALUE, value)
                    .onConflict(CLIENT_PROPERTIES.CLIENT, CLIENT_PROPERTIES.PROPERTY)
                    .doUpdate()
                    .set(CLIENT_PROPERTIES.VALUE, value);
        }
        final Condition current = stillOwned(player, ceiling);
        return ctx.insertInto(CLIENT_PROPERTIES, CLIENT_PROPERTIES.CLIENT, CLIENT_PROPERTIES.PROPERTY, CLIENT_PROPERTIES.VALUE)
                .select(DSL.select(DSL.val(client), DSL.val(property), DSL.val(value)).where(current))
                .onConflict(CLIENT_PROPERTIES.CLIENT, CLIENT_PROPERTIES.PROPERTY)
                .doUpdate()
                .set(CLIENT_PROPERTIES.VALUE, value)
                .where(current);
    }

    static Query gamerProperty(DSLContext ctx, long client, UUID player, int realm, String property, String value,
                               @Nullable Long ceiling) {
        if (ceiling == null) {
            return ctx.insertInto(GAMER_PROPERTIES)
                    .set(GAMER_PROPERTIES.CLIENT, client)
                    .set(GAMER_PROPERTIES.REALM, realm)
                    .set(GAMER_PROPERTIES.PROPERTY, property)
                    .set(GAMER_PROPERTIES.VALUE, value)
                    .onConflict(GAMER_PROPERTIES.CLIENT, GAMER_PROPERTIES.REALM, GAMER_PROPERTIES.PROPERTY)
                    .doUpdate()
                    .set(GAMER_PROPERTIES.VALUE, value);
        }
        final Condition current = stillOwned(player, ceiling);
        return ctx.insertInto(GAMER_PROPERTIES, GAMER_PROPERTIES.CLIENT, GAMER_PROPERTIES.REALM, GAMER_PROPERTIES.PROPERTY,
                        GAMER_PROPERTIES.VALUE)
                .select(DSL.select(DSL.val(client), DSL.val(realm), DSL.val(property), DSL.val(value)).where(current))
                .onConflict(GAMER_PROPERTIES.CLIENT, GAMER_PROPERTIES.REALM, GAMER_PROPERTIES.PROPERTY)
                .doUpdate()
                .set(GAMER_PROPERTIES.VALUE, value)
                .where(current);
    }

    /** No server has fenced the player's saved state at or above {@code ceiling}, the mark of a newer lease. */
    private static Condition stillOwned(UUID player, long ceiling) {
        return DSL.notExists(DSL.selectOne()
                .from(DSL.table(DSL.name("player_states")))
                .where(DSL.field(DSL.name("player_states", "client"), SQLDataType.UUID).eq(player))
                .and(DSL.field(DSL.name("player_states", "version"), SQLDataType.BIGINT).ge(ceiling)));
    }

    /**
     * Adds to the stored total, so every server can count for a player without overwriting another's count. Totals are
     * keyed on a hash Postgres derives from the stat's type and data, so equal jsonb data reaches the same total whatever
     * order its keys were written in, as it did when the data itself was the key.
     */
    static Query addStat(DSLContext ctx, long client, int realm, IStat stat, long amount) {
        final Field<String> type = DSL.val(stat.getStatType());
        final Field<JSONB> data = DSL.val(JSONB.jsonb(stat.getJsonData() == null ? "{}" : stat.getJsonData().toString()));
        return ctx.insertInto(CLIENT_STAT_TOTALS, CLIENT_STAT_TOTALS.CLIENT, CLIENT_STAT_TOTALS.REALM,
                        CLIENT_STAT_TOTALS.STAT_KEY, CLIENT_STAT_TOTALS.STAT_TYPE, CLIENT_STAT_TOTALS.STAT_DATA,
                        CLIENT_STAT_TOTALS.STAT)
                .values(DSL.val(client), DSL.val(realm), Routines.statKey(type, data), type, data, DSL.val(amount))
                .onConflict(CLIENT_STAT_TOTALS.CLIENT, CLIENT_STAT_TOTALS.REALM, CLIENT_STAT_TOTALS.STAT_KEY)
                .doUpdate()
                .set(CLIENT_STAT_TOTALS.STAT, CLIENT_STAT_TOTALS.STAT.plus(amount));
    }

    private static void queue(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> queue,
                              String key, String property, Query query) {
        queue.updateAndGet(map -> {
            map.computeIfAbsent(key, k -> new ConcurrentHashMap<>()).put(property, query);
            return map;
        });
    }

    private CompletableFuture<Void> writeAllTaken(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> queue,
                                                  String kind, boolean async) {
        final ConcurrentHashMap<String, ConcurrentHashMap<String, Query>> taken = queue.getAndSet(new ConcurrentHashMap<>());
        final List<Query> queries = new ArrayList<>();
        taken.forEach((key, value) -> queries.addAll(value.values()));

        return executeAsTransaction(queries, async).whenComplete((ignored, failure) -> {
            if (failure == null) {
                log.info("Updated {} with {} queries", kind, queries.size()).submit();
            } else {
                taken.forEach((key, value) -> requeue(queue, key, value));
            }
        });
    }

    private CompletableFuture<Void> writeTaken(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> queue,
                                               String key, @Nullable ConcurrentHashMap<String, Query> taken, boolean async) {
        if (taken == null || taken.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        return executeAsTransaction(new ArrayList<>(taken.values()), async).whenComplete((ignored, failure) -> {
            if (failure != null) {
                requeue(queue, key, taken);
            }
        });
    }

    /** Puts changes back after a failed write. A change queued since for the same property is newer, so it is kept. */
    private static void requeue(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> queue,
                                String key, Map<String, Query> taken) {
        queue.updateAndGet(map -> {
            final ConcurrentHashMap<String, Query> queued = map.computeIfAbsent(key, k -> new ConcurrentHashMap<>());
            taken.forEach(queued::putIfAbsent);
            return map;
        });
    }

    /** Runs {@code queries} in one transaction. The future fails when the transaction did, so the caller keeps them. */
    private CompletableFuture<Void> executeAsTransaction(@Nullable List<Query> queries, boolean async) {
        if (queries == null || queries.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        try {
            if (async) {
                return database.getAsyncDslContext().executeAsyncVoid(ctx -> {
                    ctx.transaction(config -> {
                        DSLContext ctxl = DSL.using(config);
                        ctxl.batch(queries).execute();
                    });
                }).whenComplete((ignored, ex) -> {
                    if (ex != null) {
                        log.error("Error executing queries as transaction with {} queries", queries.size(), ex).submit();
                    }
                });
            } else {
                database.getDslContext().transaction(config -> {
                    DSLContext ctxl = DSL.using(config);
                    ctxl.batch(queries).execute();
                });
                return CompletableFuture.completedFuture(null);
            }
        } catch (Exception ex) {
            log.error("Error executing queries as transaction with {} queries", queries.size(), ex).submit();
            return CompletableFuture.failedFuture(ex);
        }
    }
}
