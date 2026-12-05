package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.database.Database;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_TERRITORY;

/**
 * The chunks each clan has claimed, in the {@code clan_territory} table.
 */
@CustomLog
@Singleton
public class ClanTerritoryStore {

    private final Database database;

    @Inject
    ClanTerritoryStore(Database database) {
        this.database = database;
    }

    public void saveClanTerritory(IClan clan, String chunk) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLAN_TERRITORY)
                        .set(CLAN_TERRITORY.CLAN, clan.getId())
                        .set(CLAN_TERRITORY.CHUNK, chunk)
                        .set(CLAN_TERRITORY.REALM, Core.getCurrentRealm().getId())
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save clan territory for clan: {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    public void deleteClanTerritory(IClan clan, String chunk) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.deleteFrom(CLAN_TERRITORY)
                        .where(CLAN_TERRITORY.CLAN.eq(clan.getId()))
                        .and(CLAN_TERRITORY.CHUNK.eq(chunk))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to delete clan territory for clan: {}", clan.getName(), ex).submit();
                    return null;
                });
    }

    public List<ClanTerritory> getTerritory(Clan clan) {
        List<ClanTerritory> territory = new ArrayList<>();

        try {
            var records = database.getDslContext()
                    .selectFrom(CLAN_TERRITORY)
                    .where(CLAN_TERRITORY.CLAN.eq(clan.getId()))
                    .fetch();

            for (var territoryRecord : records) {
                String chunk = territoryRecord.get(CLAN_TERRITORY.CHUNK);
                territory.add(new ClanTerritory(chunk));
            }
        } catch (Exception ex) {
            log.error("Failed to load clan territory for {}", clan.getId(), ex).submit();
        }

        return territory;
    }

    /** The territory of every clan in {@code realm}, keyed by clan, read in one query. */
    public Map<Long, List<ClanTerritory>> getTerritoryInRealm(int realm) {
        final Map<Long, List<ClanTerritory>> territory = new HashMap<>();
        try {
            database.getDslContext()
                    .select(CLAN_TERRITORY.CLAN, CLAN_TERRITORY.CHUNK)
                    .from(CLAN_TERRITORY)
                    .where(CLAN_TERRITORY.CLAN.in(ClanRepository.inRealm(realm)))
                    .orderBy(CLAN_TERRITORY.ID)
                    .fetch()
                    .forEach(row -> territory.computeIfAbsent(row.value1(), clan -> new ArrayList<>())
                            .add(new ClanTerritory(row.value2())));
        } catch (Exception ex) {
            log.error("Failed to load the clan territory of realm {}", realm, ex).submit();
        }
        return territory;
    }

    public List<String> getTerritoryChunks(long clanId) {
        return getTerritoryChunks(List.of(clanId)).getOrDefault(clanId, List.of());
    }

    /** The claimed chunks of the clans that hold any, by clan. */
    public Map<Long, List<String>> getTerritoryChunks(Collection<Long> clanIds) {
        final Map<Long, List<String>> chunks = new HashMap<>();
        database.getDslContext()
                .select(CLAN_TERRITORY.CLAN, CLAN_TERRITORY.CHUNK)
                .from(CLAN_TERRITORY)
                .where(CLAN_TERRITORY.CLAN.in(clanIds))
                .forEach(row -> chunks.computeIfAbsent(row.value1(), id -> new ArrayList<>()).add(row.value2()));
        return chunks;
    }
}
