package me.mykindos.betterpvp.clans.clans.repository;

import me.mykindos.betterpvp.core.database.Database;
import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jooq.DSLContext;

import java.util.List;
import java.util.UUID;

/** Reads a clan's rows of {@code clan_events} back for tests, oldest first, with players as their UUIDs. */
public final class ClanEventRows {

    private ClanEventRows() {
    }

    @Value
    public static class Row {
        @NotNull String type;
        long clan;
        @Nullable UUID actor;
        @Nullable UUID target;
        @Nullable Long targetClan;
        @Nullable String clanName;
        @Nullable String targetClanName;
        @Nullable String rank;
        @Nullable String chunk;
        @Nullable String location;
        @Nullable String message;
    }

    public static @NotNull List<Row> of(@NotNull Database database, long clan) {
        return of(database.getDslContext(), clan);
    }

    public static @NotNull List<Row> of(@NotNull DSLContext ctx, long clan) {
        return ctx.fetch("""
                        SELECT e.type, e.clan, a.uuid, t.uuid, e.target_clan, e.data ->> 'clan_name',
                               e.data ->> 'target_clan_name', e.data ->> 'rank', e.data ->> 'chunk',
                               e.data ->> 'location', e.data ->> 'message'
                        FROM clan_events e
                                 LEFT JOIN clients a ON a.id = e.actor
                                 LEFT JOIN clients t ON t.id = e.target_client
                        WHERE e.clan = ?
                        ORDER BY e.occurred, e.id""", clan)
                .map(row -> new Row(row.get(0, String.class), row.get(1, Long.class), uuid(row.get(2, String.class)),
                        uuid(row.get(3, String.class)), row.get(4, Long.class), row.get(5, String.class),
                        row.get(6, String.class), row.get(7, String.class), row.get(8, String.class),
                        row.get(9, String.class), row.get(10, String.class)));
    }

    /** Every type recorded for {@code clan}, oldest first. */
    public static @NotNull List<String> types(@NotNull Database database, long clan) {
        return of(database, clan).stream().map(Row::getType).toList();
    }

    private static @Nullable UUID uuid(@Nullable String text) {
        return text == null ? null : UUID.fromString(text);
    }
}
