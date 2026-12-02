package me.mykindos.betterpvp.core.client.repository;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatBuilder;
import me.mykindos.betterpvp.core.client.stats.StatConcurrentHashMap;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.properties.PropertyContainer;
import org.jooq.DSLContext;
import org.jooq.Record2;
import org.jooq.Result;
import org.json.JSONObject;

import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GAMER_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GET_CLIENT_STATS;
import static me.mykindos.betterpvp.core.database.jooq.tables.ClientStats.CLIENT_STATS;

/** Loads a client's client and gamer properties and its stats. */
@CustomLog
final class ClientLoads {

    private final Database database;
    private final PropertyMapper propertyMapper;
    private final StatBuilder statBuilder;
    private final RealmManager realmManager;

    ClientLoads(Database database, PropertyMapper propertyMapper, StatBuilder statBuilder, RealmManager realmManager) {
        this.database = database;
        this.propertyMapper = propertyMapper;
        this.statBuilder = statBuilder;
        this.realmManager = realmManager;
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

    boolean hasCurrentRealmGamerProperties(long clientId) {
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
