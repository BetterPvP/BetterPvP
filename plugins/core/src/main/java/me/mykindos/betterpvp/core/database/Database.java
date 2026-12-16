package me.mykindos.betterpvp.core.database;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.AccessLevel;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.database.connection.IDatabaseConnection;
import me.mykindos.betterpvp.core.server.Season;
import org.jooq.DSLContext;
import org.jooq.Record3;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;

import java.time.LocalDate;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static me.mykindos.betterpvp.core.database.jooq.Tables.REALMS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.SEASONS;
import static me.mykindos.betterpvp.core.database.jooq.Tables.SERVERS;

/**
 * The Database class provides methods to execute database operations such as queries, updates,
 * batch operations, transactions, and stored procedures. It handles interactions with both local
 * and remote databases and provides asynchronous capabilities for certain operations.
 * <p>
 * This class uses dependency injection to initialize its components and includes timeout
 * handling for database operations to prevent hanging operations.
 */
@Getter
@CustomLog
@Singleton
public class Database {

    private final Core core;
    private final IDatabaseConnection connection;

    /** Runs async queries. Sized with the pool, so a query waits here for a thread rather than for a connection. */
    @Getter(AccessLevel.NONE)
    private final Executor executor;

    @Getter
    private final DSLContext dslContext;
    /**
     * Constructs a new Database instance.
     *
     * @param core       The core component of the application, responsible for providing
     *                   access to the core functionalities and objects required by the Database.
     * @param connection The IDatabaseConnection instance, managing the connection to the
     *                   database and database-related operations.
     */
    @Inject
    public Database(Core core, IDatabaseConnection connection, TypedConfig<DatabaseConfig> config) {
        this(core, connection, config.get().threads());
    }

    /** A database whose async queries share ten threads. */
    public Database(Core core, IDatabaseConnection connection) {
        this(core, connection, 10);
    }

    private Database(Core core, IDatabaseConnection connection, int threads) {
        this.core = core;
        this.connection = connection;
        final AtomicInteger count = new AtomicInteger();
        this.executor = Executors.newFixedThreadPool(threads, task -> new Thread(task, "database-" + count.incrementAndGet()));
        this.dslContext = DSL.using(
                connection.getDataSource(),
                SQLDialect.POSTGRES
        );
    }

    /**
     * Returns a DSLContext wrapper that executes queries asynchronously on a background thread.
     * Eliminates the need for CompletableFuture boilerplate in repository code.
     *
     * @return A functional interface that wraps queries with automatic async execution
     */
    public AsyncDSLContext getAsyncDslContext() {
        return getAsyncDslContext(executor);
    }

    /**
     * Returns a DSLContext wrapper that executes queries asynchronously on a provided executor.
     *
     * @param executor The executor to run the queries on
     * @return A functional interface that wraps queries with automatic async execution
     */
    public AsyncDSLContext getAsyncDslContext(Executor executor) {
        return new AsyncDSLContext(this.connection, executor);
    }


    /**
     * The id of the server with this name, giving it the next free id if it has none. Servers that start together
     * take turns, since each one takes the highest id it sees and adds one.
     */
    public int getServerId(String serverName) {
        return getDslContext().transactionResult(config -> {
            final DSLContext ctx = DSL.using(config);
            ctx.execute("SELECT pg_advisory_xact_lock(hashtext('servers'))");

            final Integer existing = ctx.select(SERVERS.ID).from(SERVERS).where(SERVERS.NAME.eq(serverName)).fetchOne(SERVERS.ID);
            if (existing != null) {
                return existing;
            }
            final Integer nextId = ctx.select(DSL.coalesce(DSL.max(SERVERS.ID), 0).add(1)).from(SERVERS).fetchOne(0, Integer.class);
            final Integer serverId = ctx.insertInto(SERVERS)
                    .set(SERVERS.ID, nextId)
                    .set(SERVERS.NAME, serverName)
                    .onConflictDoNothing()
                    .returningResult(SERVERS.ID)
                    .fetchOne(SERVERS.ID);
            if (serverId == null) {
                throw new IllegalStateException("Could not register server " + serverName + " under id " + nextId);
            }
            return serverId;
        });
    }

    /** The id of the server's realm for the season, made the same way as {@link #getServerId}. */
    public int getRealmId(int server, int season) {
        return dslContext.transactionResult(config -> {
            final DSLContext ctx = DSL.using(config);
            ctx.execute("SELECT pg_advisory_xact_lock(hashtext('realms'))");

            final Integer existing = ctx.select(REALMS.ID)
                    .from(REALMS)
                    .where(REALMS.SERVER.eq(server))
                    .and(REALMS.SEASON.eq(season))
                    .fetchOne(REALMS.ID);
            if (existing != null) {
                return existing;
            }
            final Integer nextId = ctx.select(DSL.coalesce(DSL.max(REALMS.ID), 0).add(1)).from(REALMS).fetchOne(0, Integer.class);
            final Integer realmId = ctx.insertInto(REALMS)
                    .set(REALMS.ID, nextId)
                    .set(REALMS.SERVER, server)
                    .set(REALMS.SEASON, season)
                    .onConflictDoNothing()
                    .returningResult(REALMS.ID)
                    .fetchOne(REALMS.ID);
            if (realmId == null) {
                throw new IllegalStateException("Could not make the realm for server " + server + " in season " + season);
            }
            return realmId;
        });
    }

    /**
     * Creates the season if no season for seasonId Exists
     * @param seasonId
     * @param seasonName
     */
    public Season getOrCreateSeason(int seasonId, String seasonName) {
        return dslContext.transactionResult(config -> {
            DSLContext ctx = DSL.using(config);
            Record3<Integer, String, LocalDate> result = ctx.insertInto(SEASONS)
                    .set(SEASONS.ID, seasonId)
                    .set(SEASONS.NAME, seasonName)
                    .onConflict(SEASONS.ID)
                    .doUpdate()
                    .set(SEASONS.NAME, seasonName)
                    .returningResult(SEASONS.ID, SEASONS.NAME, SEASONS.START)
                    .fetchOne();
            if (result == null) {
                log.warn("no result from getting season").submit();
                return new Season(seasonId, seasonName, LocalDate.now());
            }

            return new Season(result.get(SEASONS.ID), result.get(SEASONS.NAME), result.get(SEASONS.START));
        });


    }

}