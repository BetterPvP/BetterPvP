package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The clan events this server records itself: invites, requests and destroyed cores, which change nothing stored, and
 * on a network of one server every other event too. Elsewhere the Clans service records an op's event with the op.
 * The clan log reads them back from here.
 * <p>
 * {@code clan_events} has no generated jOOQ classes yet, so it is written in plain SQL, the same statement the service
 * uses.
 */
@CustomLog
@Singleton
public class ClanEventStore {

    private final Database database;

    @Inject
    ClanEventStore(Database database) {
        this.database = database;
    }

    /** Stores {@code event} off the main thread. A failure is logged, and the clan change it describes stands. */
    public @NotNull CompletableFuture<Void> record(@NotNull ClanEventEntry event) {
        final long id = SnowflakeIdGenerator.ID_GENERATOR.nextId();
        return database.getAsyncDslContext().executeAsyncVoid(ctx -> ctx.execute("""
                                INSERT INTO clan_events (id, clan, occurred, type, actor, target_client, target_clan, data)
                                VALUES (?, ?, now(), ?, (SELECT id FROM clients WHERE uuid = ?),
                                        (SELECT id FROM clients WHERE uuid = ?), ?, jsonb_strip_nulls(jsonb_build_object(
                                            'clan_name', ?::text,
                                            'target_clan_name', ?::text,
                                            'rank', ?::text,
                                            'chunk', ?::text,
                                            'location', ?::text)))""",
                        id, event.getClan(), event.getType().name(), uuid(event.getActor()),
                        uuid(event.getTargetMember()), event.getTargetClan(), event.getClanName(),
                        event.getTargetClanName(), event.getRank(), event.getChunk(), event.getLocation()))
                .exceptionally(ex -> {
                    log.error("Failed to record clan event {} of clan {}", event.getType(), event.getClan(), ex)
                            .submit();
                    return null;
                });
    }

    /**
     * The newest {@code limit} events of {@code clan}, newest first, with the changes other clans made toward it, such as
     * an alliance they asked for.
     */
    public @NotNull CompletableFuture<List<ClanEventRecord>> recent(long clan, int limit) {
        return database.getAsyncDslContext().executeAsync(ctx -> ctx.fetch("""
                        SELECT e.id, e.type, (EXTRACT(EPOCH FROM e.occurred) * 1000)::BIGINT, a.name, t.name,
                               e.data ->> 'clan_name', e.data ->> 'target_clan_name', e.data ->> 'rank',
                               e.data ->> 'chunk', e.data ->> 'location', e.data ->> 'message'
                        FROM clan_events e
                                 LEFT JOIN clients a ON a.id = e.actor
                                 LEFT JOIN clients t ON t.id = e.target_client
                        WHERE e.clan = ? OR e.target_clan = ?
                        ORDER BY e.occurred DESC, e.id DESC
                        LIMIT ?""", clan, clan, limit)
                .map(row -> new ClanEventRecord(row.get(0, Long.class), row.get(1, String.class),
                        row.get(2, Long.class), row.get(3, String.class), row.get(4, String.class),
                        row.get(5, String.class), row.get(6, String.class), row.get(7, String.class),
                        row.get(8, String.class), row.get(9, String.class), row.get(10, String.class))));
    }

    private static @Nullable String uuid(@Nullable UUID player) {
        return player == null ? null : player.toString();
    }
}
