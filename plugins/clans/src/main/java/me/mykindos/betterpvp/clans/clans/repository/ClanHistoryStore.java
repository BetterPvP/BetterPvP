package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.database.jooq.tables.records.GetClanKillLogsRecord;
import me.mykindos.betterpvp.clans.logging.KillClanLog;
import me.mykindos.betterpvp.core.database.Database;
import org.jetbrains.annotations.Nullable;
import org.jooq.Result;
import org.jooq.exception.DataAccessException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLANS_KILLS;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.GET_CLAN_KILL_LOGS;

/**
 * What a clan has been through: the kills between clans, and which players created or joined which clans, read from
 * the clan events.
 */
@CustomLog
@Singleton
public class ClanHistoryStore {

    private final Database database;

    @Inject
    ClanHistoryStore(Database database) {
        this.database = database;
    }

    public CompletableFuture<Void> addClanKill(long killID, @Nullable Clan killerClan, @Nullable Clan victimClan, double dominance) {
        return database.getAsyncDslContext()
                .executeAsyncVoid(ctx -> ctx.insertInto(CLANS_KILLS)
                        .set(CLANS_KILLS.KILL_ID, killID)
                        .set(CLANS_KILLS.KILLER_CLAN, killerClan != null ? killerClan.getId() : null)
                        .set(CLANS_KILLS.VICTIM_CLAN, victimClan != null ? victimClan.getId() : null)
                        .set(CLANS_KILLS.DOMINANCE, dominance)
                        .execute())
                .exceptionally(ex -> {
                    log.error("Failed to add clan kill log for kill ID {}", killID, ex).submit();
                    return null;
                });
    }

    /**
     * Retrieves a list of kill logs associated with a specific clan.
     * The logs include details about killings such as killer, victim, their respective clans, dominance, and the timestamp.
     *
     * @param clan        the clan for which the kill logs are to be retrieved
     * @param clanManager the ClanManager instance used to fetch clan details and names
     * @return a list of {@code KillClanLog} objects containing detailed information about the clan's kill history
     */
    public CompletableFuture<List<KillClanLog>> getClanKillLogs(Clan clan, ClanManager clanManager) {
        return database.getAsyncDslContext().executeAsync(ctx -> {
            List<KillClanLog> killLogs = Collections.synchronizedList(new ArrayList<>());

            try {
                Result<GetClanKillLogsRecord> killLogsRecords = GET_CLAN_KILL_LOGS(ctx.configuration(), clan.getId());

                killLogsRecords.forEach(killLogRecord -> {
                    long killerId = killLogRecord.getKiller();
                    String killerName = killLogRecord.getKillerName();
                    Long killerClanId = killLogRecord.getKillerClan();

                    Optional<Clan> killerClan = killerClanId == null
                            ? Optional.empty()
                            : clanManager.getClanById(killerClanId);
                    String killerClanName = killerClan
                            .map(Clan::getName)
                            .orElse("");

                    long victimId = killLogRecord.getVictim();
                    String victimName = killLogRecord.getVictimName();
                    Long victimClanId = killLogRecord.getVictimClan();

                    Optional<Clan> victimClan = victimClanId == null
                            ? Optional.empty()
                            : clanManager.getClanById(victimClanId);
                    String victimClanName = victimClan
                            .map(Clan::getName)
                            .orElse("");

                    double dominance = killLogRecord.getDominance();
                    long time = killLogRecord.getTimeVal();

                    killLogs.add(new KillClanLog(killerName, killerId, killerClanName, killerClan.orElse(null),
                            victimName, victimId, victimClanName, victimClan.orElse(null),
                            dominance, time));
                });


            } catch (DataAccessException ex) {
                log.error("Failed to get ClanUUID logs", ex).submit();
            }

            return killLogs;
        });
    }

    /**
     * The clans {@code playerID} created or joined, by id, in the order they first did. A clan is named as it is now, or
     * as it was when it was disbanded.
     */
    public Map<Long, String> getClansByPlayer(UUID playerID) {
        final Map<Long, String> clans = new LinkedHashMap<>();
        database.getDslContext().fetch("""
                        SELECT e.clan, COALESCE(c.name, e.data ->> 'clan_name', e.clan::TEXT)
                        FROM clan_events e
                                 JOIN clients p ON p.id = e.actor
                                 LEFT JOIN clans c ON c.id = e.clan
                        WHERE p.uuid = ? AND e.type IN ('CREATE', 'JOIN')
                        ORDER BY e.occurred, e.id""", playerID.toString())
                .forEach(row -> clans.putIfAbsent(row.get(0, Long.class), row.get(1, String.class)));
        return clans;
    }
}
