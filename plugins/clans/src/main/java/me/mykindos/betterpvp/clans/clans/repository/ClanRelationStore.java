package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.database.Database;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLANS_DOMINANCE_SCALE;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_ALLIANCES;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLAN_ENEMIES;

/**
 * Alliances, trust and enmity between clans, with the dominance each enemy holds and the scale it is earned on.
 */
@CustomLog
@Singleton
public class ClanRelationStore {

    private final Database database;

    @Inject
    ClanRelationStore(Database database) {
        this.database = database;
    }

    public void saveClanAlliance(IClan clan, ClanAlliance alliance) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLAN_ALLIANCES)
                        .set(CLAN_ALLIANCES.CLAN, clan.getId())
                        .set(CLAN_ALLIANCES.ALLY_CLAN, alliance.getClan().getId())
                        .set(CLAN_ALLIANCES.TRUSTED, alliance.isTrusted() ? 1 : 0)
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save clan alliance for {} and {}", clan.getName(), alliance.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public void deleteClanAlliance(IClan clan, ClanAlliance alliance) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.deleteFrom(CLAN_ALLIANCES)
                        .where(CLAN_ALLIANCES.CLAN.eq(clan.getId()))
                        .and(CLAN_ALLIANCES.ALLY_CLAN.eq(alliance.getClan().getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to delete clan alliance for {} and {}", clan.getName(), alliance.getClan().getName(), ex).submit();
                    return null;
                });
    }

    /** The alliances of every clan in {@code realm}: each clan's allies, mapped to whether they are trusted. */
    public Map<Long, Map<Long, Boolean>> getAlliancesInRealm(int realm) {
        final Map<Long, Map<Long, Boolean>> alliances = new HashMap<>();
        try {
            database.getDslContext()
                    .selectFrom(CLAN_ALLIANCES)
                    .where(CLAN_ALLIANCES.CLAN.in(ClanRepository.inRealm(realm)))
                    .orderBy(CLAN_ALLIANCES.ID)
                    .fetch()
                    .forEach(row -> alliances.computeIfAbsent(row.getClan(), clan -> new LinkedHashMap<>())
                            .put(row.getAllyClan(), row.getTrusted() != 0));
        } catch (Exception ex) {
            log.error("Failed to load the clan alliances of realm {}", realm, ex).submit();
        }
        return alliances;
    }

    /** The enmities of every clan in {@code realm}: each clan's enemies, mapped to its dominance over them. */
    public Map<Long, Map<Long, Integer>> getEnemiesInRealm(int realm) {
        final Map<Long, Map<Long, Integer>> enemies = new HashMap<>();
        try {
            database.getDslContext()
                    .selectFrom(CLAN_ENEMIES)
                    .where(CLAN_ENEMIES.CLAN.in(ClanRepository.inRealm(realm)))
                    .orderBy(CLAN_ENEMIES.ID)
                    .fetch()
                    .forEach(row -> enemies.computeIfAbsent(row.getClan(), clan -> new LinkedHashMap<>())
                            .put(row.getEnemyClan(), row.getDominance()));
        } catch (Exception ex) {
            log.error("Failed to load the clan enemies of realm {}", realm, ex).submit();
        }
        return enemies;
    }

    /** The clans {@code clanId} is allied with, mapped to whether the alliance is trusted. */
    public Map<Long, Boolean> getAllianceIds(long clanId) {
        return getAllianceIds(List.of(clanId)).getOrDefault(clanId, new HashMap<>());
    }

    /** The alliances of the clans that have any, by clan, each mapped to whether it is trusted. */
    public Map<Long, Map<Long, Boolean>> getAllianceIds(Collection<Long> clanIds) {
        final Map<Long, Map<Long, Boolean>> alliances = new HashMap<>();
        database.getDslContext()
                .selectFrom(CLAN_ALLIANCES)
                .where(CLAN_ALLIANCES.CLAN.in(clanIds))
                .forEach(row -> alliances.computeIfAbsent(row.get(CLAN_ALLIANCES.CLAN), id -> new HashMap<>())
                        .put(row.get(CLAN_ALLIANCES.ALLY_CLAN), row.get(CLAN_ALLIANCES.TRUSTED) != 0));
        return alliances;
    }

    /** The clans {@code clanId} is an enemy of, mapped to its dominance over each. */
    public Map<Long, Integer> getEnemyIds(long clanId) {
        return getEnemyIds(List.of(clanId)).getOrDefault(clanId, new HashMap<>());
    }

    /** The enemies of the clans that have any, by clan, each mapped to the clan's dominance over it. */
    public Map<Long, Map<Long, Integer>> getEnemyIds(Collection<Long> clanIds) {
        final Map<Long, Map<Long, Integer>> enemies = new HashMap<>();
        database.getDslContext()
                .selectFrom(CLAN_ENEMIES)
                .where(CLAN_ENEMIES.CLAN.in(clanIds))
                .forEach(row -> enemies.computeIfAbsent(row.get(CLAN_ENEMIES.CLAN), id -> new HashMap<>())
                        .put(row.get(CLAN_ENEMIES.ENEMY_CLAN), row.get(CLAN_ENEMIES.DOMINANCE)));
        return enemies;
    }

    public void saveTrust(IClan clan, ClanAlliance alliance) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.update(CLAN_ALLIANCES)
                        .set(CLAN_ALLIANCES.TRUSTED, alliance.isTrusted() ? 1 : 0)
                        .where(CLAN_ALLIANCES.CLAN.eq(clan.getId()))
                        .and(CLAN_ALLIANCES.ALLY_CLAN.eq(alliance.getClan().getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save clan alliance trust for {} and {}", clan.getName(), alliance.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public void saveClanEnemy(IClan clan, ClanEnemy enemy) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLAN_ENEMIES)
                        .set(CLAN_ENEMIES.CLAN, clan.getId())
                        .set(CLAN_ENEMIES.ENEMY_CLAN, enemy.getClan().getId())
                        .set(CLAN_ENEMIES.DOMINANCE, (int) enemy.getDominance())
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to save clan enemy for {} and {}", clan.getName(), enemy.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public void deleteClanEnemy(IClan clan, ClanEnemy enemy) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.deleteFrom(CLAN_ENEMIES)
                        .where(CLAN_ENEMIES.CLAN.eq(clan.getId()))
                        .and(CLAN_ENEMIES.ENEMY_CLAN.eq(enemy.getClan().getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to delete clan enemy for {} and {}", clan.getName(), enemy.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public void updateDominance(IClan clan, ClanEnemy enemy) {
        database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.update(CLAN_ENEMIES)
                        .set(CLAN_ENEMIES.DOMINANCE, (int) enemy.getDominance())
                        .where(CLAN_ENEMIES.CLAN.eq(clan.getId()))
                        .and(CLAN_ENEMIES.ENEMY_CLAN.eq(enemy.getClan().getId()))
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to update clan enemy dominance for {} and {}", clan.getName(), enemy.getClan().getName(), ex).submit();
                    return null;
                });
    }

    public Map<Integer, Double> getDominanceScale() {
        HashMap<Integer, Double> dominanceScale = new HashMap<>();

        try {
            database.getDslContext()
                    .selectFrom(CLANS_DOMINANCE_SCALE)
                    .fetch()
                    .forEach(dominanceScaleRecord -> dominanceScale.put(
                            dominanceScaleRecord.get(CLANS_DOMINANCE_SCALE.CLAN_SIZE),
                            dominanceScaleRecord.get(CLANS_DOMINANCE_SCALE.DOMINANCE)
                    ));
        } catch (Exception ex) {
            log.error("Failed to load dominance scale", ex).submit();
        }

        return dominanceScale;
    }
}
