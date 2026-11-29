package me.mykindos.betterpvp.core.client.repository;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.punishments.Punishment;
import me.mykindos.betterpvp.core.client.punishments.PunishmentRepository;
import me.mykindos.betterpvp.core.client.rewards.RewardBox;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatBuilder;
import me.mykindos.betterpvp.core.client.stats.StatConcurrentHashMap;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.jooq.tables.records.ClientsRecord;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.properties.PropertyContainer;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import org.jetbrains.annotations.Nullable;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jooq.Query;
import org.jooq.Record2;
import org.jooq.Result;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_IPS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_NAME_HISTORY;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_REWARDS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GAMER_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GET_CLIENT_STATS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.IGNORES;
import static me.mykindos.betterpvp.core.database.jooq.tables.ClientStats.CLIENT_STATS;
import static me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator.ID_GENERATOR;


@CustomLog
@Singleton
public class ClientSQLLayer {

    private final Database database;
    private final PropertyMapper propertyMapper;
    private final StatBuilder statBuilder;
    private final RealmManager realmManager;
    @Getter
    private final PunishmentRepository punishmentRepository;


    private final AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> queuedPropertyUpdates;
    private final AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> queuedSharedPropertyUpdates;
    private final AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> queuedStatUpdates;
    private final TypedConfig<ClientConfig> clientConfig;
    private static final ThreadLocal<Map<UUID, Client>> LOADING_CLIENTS = ThreadLocal.withInitial(HashMap::new);

    @Inject
    public ClientSQLLayer(Database database, PropertyMapper propertyMapper, StatBuilder statBuilder, RealmManager realmManager, PunishmentRepository punishmentRepository, TypedConfig<ClientConfig> clientConfig) {
        this.clientConfig = clientConfig;
        this.database = database;
        this.propertyMapper = propertyMapper;
        this.statBuilder = statBuilder;
        this.realmManager = realmManager;
        this.punishmentRepository = punishmentRepository;
        this.queuedPropertyUpdates = new AtomicReference<>(new ConcurrentHashMap<>());
        this.queuedSharedPropertyUpdates = new AtomicReference<>(new ConcurrentHashMap<>());
        this.queuedStatUpdates = new AtomicReference<>(new ConcurrentHashMap<>());
    }

    public Client create(UUID uuid, String name) {
        long id = ID_GENERATOR.nextId();
        final Gamer gamer = new Gamer(id, uuid.toString());
        final Client created = new Client(id, gamer, uuid.toString(), name, Rank.PLAYER);
        save(created);
        created.setNewClient(true);
        return created;
    }

    public Optional<Client> getAndUpdate(UUID uuid) {
        return getClient(uuid);
    }

    public Optional<Client> getClient(@Nullable UUID uuid) {
        if (uuid == null) {
            return Optional.empty();
        }

        // Check if this client is already being loaded by UUID
        Map<UUID, Client> loadingClients = LOADING_CLIENTS.get();
        Client loadingClient = loadingClients.get(uuid);

        if (loadingClient != null) {
            // We're already loading this client - return the partially loaded client
            log.warn("Returning partially loaded client for uuid: {}", uuid).submit();
            return Optional.of(loadingClient);
        }

        try {
            DSLContext ctx = database.getDslContext();

            ClientsRecord clientsRecord = ctx.selectFrom(CLIENTS)
                    .where(CLIENTS.UUID.eq(uuid.toString()))
                    .fetchOne();
            if (clientsRecord != null) {
                long id = clientsRecord.getId();
                String name = clientsRecord.getName();

                Rank rank = Rank.PLAYER;
                try {
                    rank = Rank.valueOf(clientsRecord.getRank());
                } catch (IllegalArgumentException ex) {
                    log.warn("Invalid rank for " + name + " (" + uuid + ")").submit();
                }

                Gamer gamer = new Gamer(id, uuid.toString());
                Client client = new Client(id, gamer, uuid.toString(), name, rank);
                loadingClients.put(uuid, client);
                loadAdditionalClientData(client);

                return Optional.of(client);

            } else {
                log.warn("Failed to find client with UUID {}", uuid.toString()).submit();
            }
        } catch (DataAccessException ex) {
            log.error("Error loading client: {}", uuid.toString(), ex).submit();
        } finally {
            loadingClients.remove(uuid);
        }

        return Optional.empty();

    }

    public Optional<Client> getClient(@Nullable String name) {
        if (name == null) {
            return Optional.empty();
        }

        try {
            ClientsRecord clientRecord = database.getDslContext().selectFrom(CLIENTS)
                    .where(CLIENTS.NAME.equalIgnoreCase(name))
                    .fetchOne();

            if (clientRecord != null) {
                UUID uuid = UUID.fromString(clientRecord.get(CLIENTS.UUID));
                String actualName = clientRecord.get(CLIENTS.NAME);
                Rank rank = Rank.valueOf(clientRecord.get(CLIENTS.RANK));
                long clientId = clientRecord.get(CLIENTS.ID);

                Gamer gamer = new Gamer(clientId, uuid.toString());
                Client client = new Client(clientId, gamer, uuid.toString(), actualName, rank);

                loadAdditionalClientData(client);
                return Optional.of(client);
            }
        } catch (Exception ex) {
            log.error("Error loading client", ex).submit();
        }

        return Optional.empty();
    }

    /**
     * Loads additional client data concurrently (punishments, ignores, properties).
     *
     * @param client The client to load data for
     */
    private void loadAdditionalClientData(Client client) {
        CompletableFuture<List<Punishment>> punishmentsFuture = database.getAsyncDslContext()
                .executeAsync(ctx -> punishmentRepository.getPunishmentsForClient(client))
                .orTimeout(3, TimeUnit.SECONDS)
                .exceptionally(ex -> {
                    log.error("Error loading punishments for client {}", client.getUuid(), ex).submit();
                    return List.of();
                });

        CompletableFuture<Set<UUID>> ignoresFuture = database.getAsyncDslContext()
                .executeAsync(ctx -> getIgnoresForClient(client))
                .orTimeout(3, TimeUnit.SECONDS)
                .exceptionally(ex -> {
                    log.error("Error loading ignores for client {}", client.getUuid(), ex).submit();
                    return Set.of();
                });

        CompletableFuture<Void> propertiesFuture = loadRequiredPropertiesConcurrently(client)
                .orTimeout(5, TimeUnit.SECONDS)
                .whenComplete((ignored, ex) -> {
                    if (ex != null) {
                        log.error("Error loading required properties for client {}", client.getUuid(), ex).submit();
                        ex.printStackTrace();
                    }
                });

        CompletableFuture<Void> statsFuture = loadStatsAsync(client)
                .orTimeout(2, TimeUnit.SECONDS)
                .exceptionally(ex -> {
                    log.error("Error loading stats for client {}", client.getUuid(), ex).submit();
                    return null;
                });

        CompletableFuture.allOf(punishmentsFuture, ignoresFuture, propertiesFuture, statsFuture).join();

        client.getPunishments().addAll(punishmentsFuture.getNow(List.of()));
        client.getIgnores().addAll(ignoresFuture.getNow(Set.of()));
    }

    private Set<UUID> getIgnoresForClient(Client client) {
        Set<UUID> ignores = new HashSet<>();

        try {
            database.getDslContext().select(CLIENTS.UUID)
                    .from(IGNORES)
                    .innerJoin(CLIENTS).on(IGNORES.IGNORED.eq(CLIENTS.ID))
                    .where(IGNORES.CLIENT.eq(client.getId()))
                    .fetch()
                    .forEach(ignoreRecord -> {
                        UUID ignored = UUID.fromString(ignoreRecord.get(CLIENTS.UUID));
                        ignores.add(ignored);
                    });
        } catch (Exception ex) {
            log.error("Error loading ignores for client {}", client.getUuid(), ex).submit();
        }

        return ignores;
    }

    public int getTotalClients() {
        return database.getDslContext().fetchCount(CLIENTS);
    }

    /**
     * Asynchronously loads properties from a database result and maps them to the provided property container.
     *
     * @param propertyContainer The container where the parsed properties will be stored.
     * @return A CompletableFuture that completes when the properties have been successfully loaded and mapped.
     */
    private void loadPropertiesAsync(Result<Record2<String, String>> result,
                                     PropertyContainer propertyContainer) {
        if (result != null) {
            propertyMapper.parseProperties(result, propertyContainer);
        }
    }

    /**
     * Loads client properties asynchronously.
     *
     * @param client The client to load properties for
     * @return A CompletableFuture that completes when properties are loaded
     */
    public CompletableFuture<Void> loadClientPropertiesAsync(Client client) {
        return database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            Result<Record2<String, String>> result = ctx.select(CLIENT_PROPERTIES.PROPERTY, CLIENT_PROPERTIES.VALUE)
                    .from(CLIENT_PROPERTIES)
                    .where(CLIENT_PROPERTIES.CLIENT.eq(client.getId()))
                    .fetch();
            loadPropertiesAsync(result, client);
        });
    }

    /**
     * Loads gamer properties asynchronously.
     *
     * @param client The client containing the gamer to load properties for
     * @return A CompletableFuture that completes when properties are loaded
     */
    public CompletableFuture<Void> loadGamerPropertiesAsync(Client client) {
        return database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            Gamer gamer = client.getGamer();
            Result<Record2<String, String>> result = fetchGamerProperties(ctx, client.getId());
            log.info("Fetched {} gamer properties for client {} ({})", result.size(), client.getName(), client.getUuid()).submit();
            loadPropertiesAsync(result, gamer);
        });
    }

    private Result<Record2<String, String>> fetchGamerProperties(DSLContext ctx, long clientId) {
        return ctx.select(GAMER_PROPERTIES.PROPERTY, GAMER_PROPERTIES.VALUE)
                .from(GAMER_PROPERTIES)
                .where(GAMER_PROPERTIES.CLIENT.eq(clientId))
                .and(GAMER_PROPERTIES.REALM.eq(Core.getCurrentRealm().getId()))
                .fetch();
    }

    public boolean hasCurrentRealmGamerProperties(long clientId) {
        Integer propertyCount = database.getDslContext()
                .selectCount()
                .from(GAMER_PROPERTIES)
                .where(GAMER_PROPERTIES.CLIENT.eq(clientId))
                .and(GAMER_PROPERTIES.REALM.eq(Core.getCurrentRealm().getId()))
                .fetchOne(0, Integer.class);

        return propertyCount != null && propertyCount > 0;
    }

    public CompletableFuture<Void> loadStatsAsync(Client client) {
        final StatContainer statContainer = client.getStatContainer();

        return database.getAsyncDslContext().executeAsyncVoid(context -> {
            final StatConcurrentHashMap tempMap = new StatConcurrentHashMap();
            GET_CLIENT_STATS(context.configuration(), client.getId())
                    .forEach(rec -> {
                        final int realm = rec.getRealm();
                        final String statType = rec.getStattype();
                        final JSONObject statData = new JSONObject(rec.getData().toString());
                        final IStat stat = statBuilder.getStatForStatData(statType, statData);
                        final long value = rec.get(CLIENT_STATS.STAT);
                        try {
                            tempMap.put(realmManager.getObject(realm).orElseThrow(), stat, value, true);
                        } catch (Exception e) {
                            log.error("Error saving stat {} ({}), realm {}, value {}", stat, statType, realm, value, e).submit();
                        }
                    });
            statContainer.getStats().copyFrom(tempMap);
        }).exceptionally(ex -> {
            log.error("Error loading stats for " + client.getUuid(), ex).submit();
            return null;
        });
    }

    /**
     * Loads required client and gamer properties concurrently.
     *
     * @param client The client to load properties for
     * @return A CompletableFuture that completes when all properties are loaded
     */
    public CompletableFuture<Void> loadRequiredPropertiesConcurrently(Client client) {
        CompletableFuture<Void> clientPropertiesFuture = loadClientPropertiesAsync(client);
        CompletableFuture<Void> gamerPropertiesFuture = loadGamerPropertiesAsync(client);
        return CompletableFuture.allOf(clientPropertiesFuture, gamerPropertiesFuture);
    }


    public CompletableFuture<Void> save(Client object) {
        final CompletableFuture<Void> saved = database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            ctx.transaction(config -> {
                DSLContext ctxl = DSL.using(config);

                ctxl.insertInto(CLIENTS)
                        .set(CLIENTS.ID, object.getId())
                        .set(CLIENTS.UUID, object.getUuid())
                        .set(CLIENTS.NAME, object.getName())
                        .onConflict(CLIENTS.UUID)
                        .doUpdate()
                        .set(CLIENTS.NAME, object.getName())
                        .set(CLIENTS.RANK, object.getRank().name())
                        .execute();

                // Prevent possibility of clients with same name
                // This happens if someone name changes and never joins server again, and then someone else takes their name
                ctxl.update(CLIENTS)
                        .set(CLIENTS.NAME, object.getName() + "-" + System.currentTimeMillis())
                        .where(CLIENTS.UUID.ne(object.getUuid()))
                        .and(CLIENTS.NAME.eq(object.getName()))
                        .execute();
            });
        }).exceptionally(throwable -> {
            log.error("Failed to save client " + object.getUuid(), throwable).submit();
            return null;
        });

        // Gamer
        final Gamer gamer = object.getGamer();
        gamer.getProperties().getMap().forEach((key, value) -> saveGamerProperty(gamer, key, value));
        return saved;
    }

    public void saveIgnore(Client client, Client ignored) {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> ctx.insertInto(IGNORES)
                .set(IGNORES.CLIENT, client.getId())
                .set(IGNORES.IGNORED, ignored.getId())
                .execute()).exceptionally(ex -> {
            log.error("Error saving ignore for " + client.getUuid() + " (ignored: " + ignored.getUuid() + ")", ex).submit();
            return null;
        });
    }

    public void removeIgnore(Client client, Client ignored) {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> ctx.deleteFrom(IGNORES)
                .where(IGNORES.CLIENT.eq(client.getId()))
                .and(IGNORES.IGNORED.eq(ignored.getId()))
                .execute()).exceptionally(ex -> {
            log.error("Error removing ignore for " + client.getUuid() + " (ignored: " + ignored.getUuid() + ")", ex).submit();
            return null;
        });
    }

    public void saveProperty(Client client, String property, Object value) {
        saveProperty(client, property, value, null);
    }

    /**
     * Queues a client property write.
     *
     * @param ceiling the save version above the lease this server holds the player under, so the write is dropped
     *                once a newer owner has fenced the player, or null to write whoever owns them
     */
    public void saveProperty(Client client, String property, Object value, @Nullable Long ceiling) {
        final Query query = clientProperty(database.getDslContext(), client.getId(), UUID.fromString(client.getUuid()),
                property, value.toString(), ceiling);
        queuedSharedPropertyUpdates.updateAndGet(map -> {
            ConcurrentHashMap<String, Query> propertyUpdates = map.computeIfAbsent(client.getUuid(), k -> new ConcurrentHashMap<>());
            propertyUpdates.put(property, query);
            return map;
        });
    }

    public void saveGamerProperty(Gamer gamer, String property, Object value) {
        saveGamerProperty(gamer, property, value, null);
    }

    /** Queues a gamer property write, fenced like {@link #saveProperty(Client, String, Object, Long)}. */
    public void saveGamerProperty(Gamer gamer, String property, Object value, @Nullable Long ceiling) {
        final Query query = gamerProperty(database.getDslContext(), gamer.getId(), UUID.fromString(gamer.getUuid()),
                Core.getCurrentRealm().getId(), property, value.toString(), ceiling);
        queuedPropertyUpdates.updateAndGet(map -> {
            ConcurrentHashMap<String, Query> propertyUpdates = map.computeIfAbsent(gamer.getUuid(), k -> new ConcurrentHashMap<>());
            propertyUpdates.put(property, query);
            return map;
        });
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

    /** Client properties of the player written on this server and not yet saved. */
    public Set<String> pendingClientProperties(UUID uuid) {
        final ConcurrentHashMap<String, Query> pending = queuedSharedPropertyUpdates.get().get(uuid.toString());
        return pending == null ? Set.of() : Set.copyOf(pending.keySet());
    }


    /** Writes the player's queued changes. A write that fails puts its changes back and fails the future. */
    public CompletableFuture<Void> processPropertyUpdates(UUID uuid, boolean async) {
        final String key = uuid.toString();
        final CompletableFuture<Void> shared = writeTaken(queuedSharedPropertyUpdates, key,
                queuedSharedPropertyUpdates.get().remove(key), async);
        final CompletableFuture<Void> gamer = writeTaken(queuedPropertyUpdates, key,
                queuedPropertyUpdates.get().remove(key), async);
        final CompletableFuture<Void> stats = writeTaken(queuedStatUpdates, key,
                queuedStatUpdates.get().remove(key), async);

        return CompletableFuture.allOf(shared, gamer, stats).thenRun(() -> {
            log.info("Updated stats for {}", uuid).submit();
        });
    }

    /** Writes every queued change. Each kind that fails puts its changes back and fails the future. */
    public CompletableFuture<Void> processPropertyUpdates(boolean async) {

        log.info("Beginning to process stat updates").submit();

        final CompletableFuture<Void> gamerFuture = writeAllTaken(queuedPropertyUpdates, "gamer properties", async);
        final CompletableFuture<Void> sharedFuture = writeAllTaken(queuedSharedPropertyUpdates, "client properties", async);
        final CompletableFuture<Void> statFuture = writeAllTaken(queuedStatUpdates, "client stats", async);
        return CompletableFuture.allOf(gamerFuture, sharedFuture, statFuture);
    }

    private CompletableFuture<Void> writeAllTaken(AtomicReference<ConcurrentHashMap<String, ConcurrentHashMap<String, Query>>> queue,
                                                  String kind, boolean async) {
        final ConcurrentHashMap<String, ConcurrentHashMap<String, Query>> taken = queue.getAndSet(new ConcurrentHashMap<>());
        final List<Query> queries = new ArrayList<>();
        taken.forEach((key, value) -> queries.addAll(value.values()));

        return executeQueriesAsTransaction(queries, async).whenComplete((ignored, failure) -> {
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
        return executeQueriesAsTransaction(new ArrayList<>(taken.values()), async).whenComplete((ignored, failure) -> {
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

    /** Adds each client's unsaved stat gains to the stored totals, handing them back if the write fails. */
    public CompletableFuture<Void> processStatUpdates(Set<Client> clients, Realm realm) {
        final Map<Client, Map<IStat, Long>> taken = new HashMap<>();
        final List<Query> statementsToRun = new ArrayList<>();
        for (Client client : clients) {
            final Map<IStat, Long> grown = client.getStatContainer().takeUnsaved();
            taken.put(client, grown);
            statementsToRun.addAll(getStatUpdates(client, realm, grown));
        }
        return executeQueriesAsTransaction(statementsToRun, true).whenComplete((ignored, failure) -> {
            if (failure != null) {
                taken.forEach((client, grown) -> client.getStatContainer().giveBack(grown));
            }
        });
    }

    private List<Query> getStatUpdates(Client client, Realm realm, Map<IStat, Long> grown) {
        if (!clientConfig.get().isStatsEnabled()) {
            // Stats persistence is disabled via feature flag. In-memory values are preserved for
            // display but will not be written to the database.
            return List.of();
        }
        return grown.entrySet().stream()
                .filter(entry -> entry.getValue() != 0)
                .map(entry -> getAddStat(client.getStatContainer(), realm, entry.getKey(), entry.getValue()))
                .toList();
    }

    private Query getAddStat(StatContainer statContainer, Realm realm, IStat stat, long amount) {
        log.debug("Saving {}", stat.getStatType()).submit();
        return addStat(database.getDslContext(), statContainer.getClient().getId(), realm.getId(), stat, amount);
    }

    // Adds to the stored total, so every server can count for a player without overwriting another's count
    static Query addStat(DSLContext ctx, long client, int realm, IStat stat, long amount) {
        return ctx.insertInto(CLIENT_STATS)
                .set(CLIENT_STATS.CLIENT, client)
                .set(CLIENT_STATS.REALM, realm)
                .set(CLIENT_STATS.STATTYPE, stat.getStatType())
                .set(CLIENT_STATS.STATDATA, JSONB.jsonb(stat.getJsonData() == null ? "{}" : stat.getJsonData().toString()))
                .set(CLIENT_STATS.STAT, amount)
                .onDuplicateKeyUpdate()
                .set(CLIENT_STATS.STAT, CLIENT_STATS.STAT.plus(amount));
    }


    /**
     * Executes a list of jOOQ queries as a single transaction.
     *
     * @param queries The list of jOOQ Query objects to execute
     * @return a future that fails when the transaction did, so the caller can keep what it did not write
     */
    private CompletableFuture<Void> executeQueriesAsTransaction(@Nullable List<Query> queries, boolean async) {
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

    public List<String> getPreviousNames(Client client) {
        List<String> names = new ArrayList<>();

        try {
            database.getDslContext().selectFrom(CLIENT_NAME_HISTORY)
                    .where(CLIENT_NAME_HISTORY.CLIENT.eq(client.getId()))
                    .fetch()
                    .forEach(nameRecord -> names.add(nameRecord.get(CLIENT_NAME_HISTORY.NAME)));
        } catch (Exception ex) {
            log.error("Error getting previous names for " + client.getName(), ex).submit();
        }

        return names;
    }

    public void updateClientName(Client client, String name) {
        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            ctx.transaction(config -> {
                DSLContext ctxl = DSL.using(config);

                // Update client name
                ctxl.update(CLIENTS)
                        .set(CLIENTS.NAME, name)
                        .where(CLIENTS.UUID.eq(client.getUuid()))
                        .execute();

                // Prevent possibility of clients with same name
                // This happens if someone name changes and never joins server again, and then someone else takes their name
                ctxl.update(CLIENTS)
                        .set(CLIENTS.NAME, name + "-" + System.currentTimeMillis())
                        .where(CLIENTS.UUID.ne(client.getUuid()))
                        .and(CLIENTS.NAME.eq(name)).execute();

                // Insert old name into history if not already present
                ctxl.insertInto(CLIENT_NAME_HISTORY)
                        .set(CLIENT_NAME_HISTORY.CLIENT, client.getId())
                        .set(CLIENT_NAME_HISTORY.NAME, client.getName())
                        .set(CLIENT_NAME_HISTORY.LAST_SEEN, System.currentTimeMillis())
                        .onConflict(CLIENT_NAME_HISTORY.CLIENT, CLIENT_NAME_HISTORY.NAME)
                        .doNothing()
                        .execute();
            });
        }).exceptionally(ex -> {
            log.error("Error updating client name for " + client.getUuid(), ex).submit();
            return null;
        });


    }

    public RewardBox getRewardBox(Client client) {
        RewardBox rewardBox = new RewardBox();

        try {
            String rewards = database.getDslContext()
                    .select(CLIENT_REWARDS.REWARDS)
                    .from(CLIENT_REWARDS)
                    .where(CLIENT_REWARDS.CLIENT.eq(client.getId()))
                    .fetchOne(CLIENT_REWARDS.REWARDS);

            if (rewards == null) {
                rewards = UtilItem.serializeItemStackList(new ArrayList<>());
            }
            rewardBox.read(rewards);
        } catch (Exception ex) {
            log.error("Error getting rewards box for " + client.getName(), ex).submit();
            throw new RuntimeException(ex);
        }

        return rewardBox;
    }

    public CompletableFuture<Integer> updateClientRewards(Client client, RewardBox rewardBox) {
        final DSLContext ctx = database.getDslContext();
        try {
            final int rows = ctx.insertInto(CLIENT_REWARDS)
                    .set(CLIENT_REWARDS.CLIENT, client.getId())
                    .set(CLIENT_REWARDS.SEASON, Core.getCurrentRealm().getSeason().getId())
                    .set(CLIENT_REWARDS.REWARDS, rewardBox.serialize())
                    .onConflict(CLIENT_REWARDS.CLIENT, CLIENT_REWARDS.SEASON)
                    .doUpdate()
                    .set(CLIENT_REWARDS.REWARDS, rewardBox.serialize())
                    .execute();
            return CompletableFuture.completedFuture(rows);
        } catch (Exception ex) {
            log.error("Error updating rewards for " + client.getName(), ex).submit();
            throw new RuntimeException(ex);
        }
    }

    public void saveClientAddress(Client client, String address) {
        database.getAsyncDslContext().executeAsync(ctx -> {
            return ctx.insertInto(CLIENT_IPS)
                    .set(CLIENT_IPS.CLIENT, client.getId())
                    .set(CLIENT_IPS.IP_HASH, address)
                    .set(CLIENT_IPS.LAST_SEEN, System.currentTimeMillis())
                    .onConflict(CLIENT_IPS.CLIENT, CLIENT_IPS.IP_HASH)
                    .doUpdate()
                    .set(CLIENT_IPS.LAST_SEEN, System.currentTimeMillis())
                    .execute();
        }).exceptionally(ex -> {
            log.error("Error saving client IP address for " + client.getName(), ex).submit();
            throw new RuntimeException(ex);
        });
    }


}
