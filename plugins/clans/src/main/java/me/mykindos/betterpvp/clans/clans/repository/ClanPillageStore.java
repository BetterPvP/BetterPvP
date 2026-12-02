package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.pillage.StoredPillage;
import me.mykindos.betterpvp.core.database.Database;

import java.util.List;

/**
 * Pillages in progress, as each server records them, in the {@code clan_pillages} table.
 */
@CustomLog
@Singleton
public class ClanPillageStore {

    private final Database database;

    @Inject
    ClanPillageStore(Database database) {
        this.database = database;
    }

    /** The pillages that have not finished yet, by or on {@code clanId}. */
    public List<StoredPillage> getActivePillages(long clanId) {
        return readPillages("WHERE (pillager = ? OR pillaged = ?) AND finish_at > ?", clanId, clanId,
                System.currentTimeMillis());
    }

    /** Every pillage that has not finished yet. */
    public List<StoredPillage> getActivePillages() {
        return readPillages("WHERE finish_at > ?", System.currentTimeMillis());
    }

    private List<StoredPillage> readPillages(String where, Object... arguments) {
        return database.getDslContext()
                .fetch("SELECT pillager, pillaged, started_at, finish_at FROM clan_pillages " + where, arguments)
                .map(row -> new StoredPillage(row.get(0, Long.class), row.get(1, Long.class), row.get(2, Long.class),
                        row.get(3, Long.class)));
    }

    /** Records a pillage for a network of one server, where nothing else writes clans. */
    public void savePillage(Pillage pillage) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.execute("""
                                INSERT INTO clan_pillages (pillager, pillaged, started_at, finish_at) VALUES (?, ?, ?, ?)
                                ON CONFLICT (pillager, pillaged) DO UPDATE
                                SET started_at = EXCLUDED.started_at, finish_at = EXCLUDED.finish_at""",
                        pillage.getPillager().getId(), pillage.getPillaged().getId(), pillage.getPillageStartTime(),
                        pillage.getPillageFinishTime()))
                .exceptionally(ex -> {
                    log.error("Failed to save the pillage of {} by {}", pillage.getPillaged().getName(),
                            pillage.getPillager().getName(), ex).submit();
                    return null;
                });
    }
}
