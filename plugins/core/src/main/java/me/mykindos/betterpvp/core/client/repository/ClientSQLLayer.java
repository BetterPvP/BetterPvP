package me.mykindos.betterpvp.core.client.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.rewards.RewardBox;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENTS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_IPS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_NAME_HISTORY;
import static me.mykindos.betterpvp.core.database.jooq.Tables.CLIENT_REWARDS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.IGNORES;
import static me.mykindos.betterpvp.core.database.jooq.Tables.PLAYER_STATES;
import static me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator.ID_GENERATOR;

@CustomLog
@Singleton
public class ClientSQLLayer {

    private final Database database;
    private final ClientWrites writes;

    @Inject
    ClientSQLLayer(Database database, ClientWrites writes) {
        this.database = database;
        this.writes = writes;
    }

    public Client create(UUID uuid, String name) {
        long id = ID_GENERATOR.nextId();
        final Gamer gamer = new Gamer(id, uuid.toString());
        final Client created = new Client(id, gamer, uuid.toString(), name, Rank.PLAYER);
        save(created);
        created.setNewClient(true);
        return created;
    }

    public int getTotalClients() {
        return database.getDslContext().fetchCount(CLIENTS);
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
        gamer.getProperties().getMap().forEach((key, value) -> writes.saveGamerProperty(gamer, key, value, null));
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
