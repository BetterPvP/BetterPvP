package me.mykindos.betterpvp.core.client.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.punishments.Punishment;
import me.mykindos.betterpvp.core.client.punishments.PunishmentRepository;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatBuilder;
import me.mykindos.betterpvp.core.client.stats.StatConcurrentHashMap;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.jooq.tables.records.ClientsRecord;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.properties.PropertyContainer;
import org.jetbrains.annotations.Nullable;
import org.jooq.DSLContext;
import org.jooq.Record2;
import org.jooq.Result;
import org.jooq.exception.DataAccessException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GAMER_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GET_CLIENT_STATS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.IGNORES;
import static me.mykindos.betterpvp.core.database.jooq.tables.ClientStats.CLIENT_STATS;

@CustomLog
@Singleton
public final class ClientLoads {

    /** Clients being loaded on this thread, so a lookup made while loading one gets the one being built. */
    private static final ThreadLocal<Map<UUID, Client>> LOADING_CLIENTS = ThreadLocal.withInitial(HashMap::new);

    private final Database database;
    private final PropertyMapper propertyMapper;
    private final StatBuilder statBuilder;
    private final RealmManager realmManager;
    private final PunishmentRepository punishmentRepository;

    @Inject
    ClientLoads(Database database, PropertyMapper propertyMapper, StatBuilder statBuilder, RealmManager realmManager,
                PunishmentRepository punishmentRepository) {
        this.database = database;
        this.propertyMapper = propertyMapper;
        this.statBuilder = statBuilder;
        this.realmManager = realmManager;
        this.punishmentRepository = punishmentRepository;
    }

    public Optional<Client> byUuid(@Nullable UUID uuid) {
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

    Optional<Client> byName(@Nullable String name) {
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

        CompletableFuture<Void> propertiesFuture = properties(client)
                .orTimeout(5, TimeUnit.SECONDS)
                .whenComplete((ignored, ex) -> {
                    if (ex != null) {
                        log.error("Error loading required properties for client {}", client.getUuid(), ex).submit();
                        ex.printStackTrace();
                    }
                });

        CompletableFuture<Void> statsFuture = stats(client)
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
    CompletableFuture<Void> clientProperties(Client client) {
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
    CompletableFuture<Void> gamerProperties(Client client) {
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

    CompletableFuture<Void> stats(Client client) {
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
    CompletableFuture<Void> properties(Client client) {
        CompletableFuture<Void> clientPropertiesFuture = clientProperties(client);
        CompletableFuture<Void> gamerPropertiesFuture = gamerProperties(client);
        return CompletableFuture.allOf(clientPropertiesFuture, gamerPropertiesFuture);
    }
}
