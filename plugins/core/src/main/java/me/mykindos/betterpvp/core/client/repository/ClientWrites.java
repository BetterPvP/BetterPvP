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
import me.mykindos.betterpvp.core.server.Realm;
import org.jetbrains.annotations.Nullable;
import org.jooq.BatchBindStep;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GAMER_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.PLAYER_STATES;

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
    private final AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>>> gamerProperties =
            new AtomicReference<>(new ConcurrentHashMap<>());
    /** Client property writes, by player then property. */
    private final AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>>> clientProperties =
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
        queue(clientProperties, client.getUuid(), property, new PropertyWrite(client.getId(),
                UUID.fromString(client.getUuid()), null, property, value.toString(), ceiling));
    }

    /** Queues a gamer property write, fenced like {@link #saveProperty(Client, String, Object, Long)}. */
    void saveGamerProperty(Gamer gamer, String property, Object value, @Nullable Long ceiling) {
        queue(gamerProperties, gamer.getUuid(), property, new PropertyWrite(gamer.getId(),
                UUID.fromString(gamer.getUuid()), Core.getCurrentRealm().getId(), property, value.toString(), ceiling));
    }

    /** Client properties of the player written on this server and not yet saved. */
    public Set<String> pendingClientProperties(UUID uuid) {
        return pending(clientProperties, uuid);
    }

    /** Gamer properties of the player written on this server and not yet saved. */
    Set<String> pendingGamerProperties(UUID uuid) {
        return pending(gamerProperties, uuid);
    }

    private static Set<String> pending(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, PropertyWrite>>> queue,
                                       UUID uuid) {
        final ConcurrentHashMap<String, PropertyWrite> pending = queue.get().get(uuid.toString());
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
        final List<StatGain> gains = new ArrayList<>();
        for (Client client : clients) {
            final Map<IStat, Long> grown = client.getStatContainer().takeUnsaved();
            taken.put(client, grown);
            gains.addAll(statUpdates(client, realm, grown));
        }
        return executeAsTransaction(gains.size(), ctx -> addStats(ctx, gains), true).whenComplete((ignored, failure) -> {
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

    /** A queued property value and the lease it was written under. The realm is null for a client property. */
    record PropertyWrite(long client, UUID player, @Nullable Integer realm, String property, String value,
                         @Nullable Long ceiling) {
    }

    /**
     * Upserts {@code rows} in one bound batch per table, which the driver sends as multi-row inserts. A row written under
     * a lease is left out once a newer owner has fenced its player. Each player's fence is read once and locked until the
     * caller's transaction ends, so no owner can fence them between the check and the write.
     */
    static void writeProperties(DSLContext ctx, Collection<PropertyWrite> rows) {
        final Map<UUID, Long> fences = fences(ctx, rows);
        // Sorted, so concurrent flushes lock rows in the same order, and one value per row, as a multi-row upsert needs
        final TreeMap<String, PropertyWrite> owned = new TreeMap<>();
        for (PropertyWrite row : rows) {
            final Long fence = fences.get(row.player());
            if (row.ceiling() == null || fence == null || fence < row.ceiling()) {
                owned.put(row.client() + "/" + row.realm() + "/" + row.property(), row);
            }
        }
        final List<PropertyWrite> client = owned.values().stream().filter(row -> row.realm() == null).toList();
        final List<PropertyWrite> gamer = owned.values().stream().filter(row -> row.realm() != null).toList();
        if (!client.isEmpty()) {
            final BatchBindStep batch = ctx.batch(ctx.insertInto(CLIENT_PROPERTIES, CLIENT_PROPERTIES.CLIENT,
                            CLIENT_PROPERTIES.PROPERTY, CLIENT_PROPERTIES.VALUE)
                    .values((Long) null, null, null)
                    .onConflict(CLIENT_PROPERTIES.CLIENT, CLIENT_PROPERTIES.PROPERTY)
                    .doUpdate()
                    .set(CLIENT_PROPERTIES.VALUE, DSL.excluded(CLIENT_PROPERTIES.VALUE)));
            client.forEach(row -> batch.bind(row.client(), row.property(), row.value()));
            batch.execute();
        }
        if (!gamer.isEmpty()) {
            final BatchBindStep batch = ctx.batch(ctx.insertInto(GAMER_PROPERTIES, GAMER_PROPERTIES.CLIENT,
                            GAMER_PROPERTIES.REALM, GAMER_PROPERTIES.PROPERTY, GAMER_PROPERTIES.VALUE)
                    .values((Long) null, null, null, null)
                    .onConflict(GAMER_PROPERTIES.CLIENT, GAMER_PROPERTIES.REALM, GAMER_PROPERTIES.PROPERTY)
                    .doUpdate()
                    .set(GAMER_PROPERTIES.VALUE, DSL.excluded(GAMER_PROPERTIES.VALUE)));
            gamer.forEach(row -> batch.bind(row.client(), row.realm(), row.property(), row.value()));
            batch.execute();
        }
    }

    /** The saved version of each player written under a lease, locked against a newer owner's fence. */
    private static Map<UUID, Long> fences(DSLContext ctx, Collection<PropertyWrite> rows) {
        final UUID[] players = rows.stream()
                .filter(row -> row.ceiling() != null)
                .map(PropertyWrite::player)
                .distinct()
                .sorted()
                .toArray(UUID[]::new);
        if (players.length == 0) {
            return Map.of();
        }
        return ctx.select(PLAYER_STATES.CLIENT, PLAYER_STATES.VERSION)
                .from(PLAYER_STATES)
                .where(PLAYER_STATES.CLIENT.eq(DSL.any(players)))
                .orderBy(PLAYER_STATES.CLIENT)
                .forShare()
                .fetchMap(PLAYER_STATES.CLIENT, PLAYER_STATES.VERSION);
    }

    /** A gain to add to a player's stored total of a stat. */
    record StatGain(long client, int realm, IStat stat, long amount) {
    }

    /**
     * Adds to the stored totals, so every server can count for a player without overwriting another's count. Totals are
     * keyed on a hash Postgres derives from the stat's type and data, so equal jsonb data reaches the same total whatever
     * order its keys were written in, as it did when the data itself was the key. The gains go in one statement, which
     * sums those that reach the same total first, since one upsert cannot touch a row twice.
     */
    static void addStats(DSLContext ctx, Collection<StatGain> gains) {
        if (gains.isEmpty()) {
            return;
        }
        final Long[] clients = new Long[gains.size()];
        final Integer[] realms = new Integer[gains.size()];
        final String[] types = new String[gains.size()];
        final String[] data = new String[gains.size()];
        final Long[] amounts = new Long[gains.size()];
        int i = 0;
        for (StatGain gain : gains) {
            clients[i] = gain.client();
            realms[i] = gain.realm();
            types[i] = gain.stat().getStatType();
            data[i] = gain.stat().getJsonData() == null ? "{}" : gain.stat().getJsonData().toString();
            amounts[i++] = gain.amount();
        }
        ctx.execute("""
                        INSERT INTO client_stat_totals (client, realm, stat_key, stat_type, stat_data, stat)
                        SELECT client, realm, key, min(type), (array_agg(data))[1], sum(amount)
                        FROM (SELECT g.client, g.realm, g.type, g.data::jsonb AS data, stat_key(g.type, g.data::jsonb) AS key, g.amount
                              FROM unnest({0}, {1}, {2}, {3}, {4}) AS g(client, realm, type, data, amount)) gains
                        GROUP BY client, realm, key
                        ORDER BY client, realm, key
                        ON CONFLICT (client, realm, stat_key) DO UPDATE SET stat = client_stat_totals.stat + excluded.stat""",
                DSL.val(clients, SQLDataType.BIGINT.array()), DSL.val(realms, SQLDataType.INTEGER.array()),
                DSL.val(types, SQLDataType.VARCHAR.array()), DSL.val(data, SQLDataType.CLOB.array()),
                DSL.val(amounts, SQLDataType.BIGINT.array()));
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

        return executeAsTransaction(rows.size(), ctx -> writeProperties(ctx, rows), async).whenComplete((ignored, failure) -> {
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
        return executeAsTransaction(rows.size(), ctx -> writeProperties(ctx, rows), async).whenComplete((ignored, failure) -> {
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
