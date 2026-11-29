package me.mykindos.betterpvp.core.framework.release;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.database.Database;
import org.jetbrains.annotations.NotNull;
import org.jooq.DSLContext;
import org.jooq.Record;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Markers read from the tables the admin console and the pack server write. A publish moves the newest
 * {@code published_at} and an unpublish moves the count, so either one changes the marker.
 */
@Singleton
public class DatabaseReleaseMarkers implements ReleaseMarkers {

    private final Supplier<DSLContext> database;

    @Inject
    public DatabaseReleaseMarkers(@NotNull Database database) {
        this(database::getDslContext);
    }

    public DatabaseReleaseMarkers(@NotNull Supplier<DSLContext> database) {
        this.database = database;
    }

    @Override
    public @NotNull String content() {
        return marker("select coalesce(max(published_at)::text, '') || '/' || count(published) as marker from content");
    }

    @Override
    public @NotNull String tuning() {
        return marker("select concat_ws('/',"
                + " (select coalesce(max(published_at)::text, '') || '/' || count(published) from purity_distributions),"
                + " (select coalesce(max(published_at)::text, '') || '/' || count(published) from purity_reforge_bias),"
                + " (select coalesce(max(published_at)::text, '') || '/' || count(published) from purity_rune_slot_distributions)"
                + ") as marker");
    }

    @Override
    public @NotNull Map<String, String> packs() {
        final Map<String, String> packs = new HashMap<>();
        for (Record record : database.get().fetch(
                "select channel, max(id)::text as marker from resource_pack_release group by channel")) {
            packs.put(record.get("channel", String.class), record.get("marker", String.class));
        }
        return packs;
    }

    private @NotNull String marker(@NotNull String query) {
        final Record record = database.get().fetchOne(query);
        return record == null ? "" : record.get("marker", String.class);
    }
}
