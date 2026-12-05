package me.mykindos.betterpvp.core.client.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.punishments.PunishmentRepository;
import me.mykindos.betterpvp.core.client.rewards.RewardBox;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatBuilder;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import org.jetbrains.annotations.Nullable;
import org.jooq.BatchBindStep;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_IPS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_NAME_HISTORY;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_REWARDS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.GAMER_PROPERTIES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.IGNORES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.PLAYER_STATES;
import static me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator.ID_GENERATOR;

@CustomLog
@Singleton
public class ClientSQLLayer {

    private final Database database;
    @Getter
    private final PunishmentRepository punishmentRepository;

    private final ClientWrites writes;
    private final ClientLoads loads;

    @Inject
    ClientSQLLayer(Database database, PropertyMapper propertyMapper, StatBuilder statBuilder, RealmManager realmManager, PunishmentRepository punishmentRepository, TypedConfig<ClientConfig> clientConfig) {
        this.database = database;
        this.punishmentRepository = punishmentRepository;
        this.writes = new ClientWrites(database, clientConfig);
        this.loads = new ClientLoads(database, propertyMapper, statBuilder, realmManager, punishmentRepository);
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
        return loads.byUuid(uuid);
    }

    public Optional<Client> getClient(@Nullable String name) {
        return loads.byName(name);
    }

    public int getTotalClients() {
        return database.getDslContext().fetchCount(CLIENTS);
    }

    public CompletableFuture<Void> loadClientPropertiesAsync(Client client) {
        return loads.clientProperties(client);
    }

    public CompletableFuture<Void> loadGamerPropertiesAsync(Client client) {
        return loads.gamerProperties(client);
    }

    public boolean hasCurrentRealmGamerProperties(long clientId) {
        return loads.hasCurrentRealmGamerProperties(clientId);
    }

    public CompletableFuture<Void> loadStatsAsync(Client client) {
        return loads.stats(client);
    }

    /** Loads the client's client and gamer properties at once. */
    public CompletableFuture<Void> loadRequiredPropertiesConcurrently(Client client) {
        return loads.properties(client);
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
        writes.saveProperty(client, property, value, ceiling);
    }

    public void saveGamerProperty(Gamer gamer, String property, Object value) {
        saveGamerProperty(gamer, property, value, null);
    }

    /** Queues a gamer property write, fenced like {@link #saveProperty(Client, String, Object, Long)}. */
    public void saveGamerProperty(Gamer gamer, String property, Object value, @Nullable Long ceiling) {
        writes.saveGamerProperty(gamer, property, value, ceiling);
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

    /** Client properties of the player written on this server and not yet saved. */
    public Set<String> pendingClientProperties(UUID uuid) {
        return writes.pendingClientProperties(uuid);
    }

    /** Writes the player's queued changes. A write that fails puts its changes back and fails the future. */
    public CompletableFuture<Void> processPropertyUpdates(UUID uuid, boolean async) {
        return writes.flush(uuid, async);
    }

    /** Writes every queued change. Each kind that fails puts its changes back and fails the future. */
    public CompletableFuture<Void> processPropertyUpdates(boolean async) {
        return writes.flushAll(async);
    }

    /** Adds each client's unsaved stat gains to the stored totals, handing them back if the write fails. */
    public CompletableFuture<Void> processStatUpdates(Set<Client> clients, Realm realm) {
        return writes.flushStats(clients, realm);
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
