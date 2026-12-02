package me.mykindos.betterpvp.clans.clans.repository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.database.jooq.tables.records.GetClanKillLogsRecord;
import me.mykindos.betterpvp.clans.logging.KillClanLog;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.logging.CachedLog;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import org.jetbrains.annotations.Nullable;
import org.jooq.Result;
import org.jooq.exception.DataAccessException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.clans.database.jooq.Tables.CLANS_KILLS;
import static me.mykindos.betterpvp.clans.database.jooq.Tables.GET_CLAN_KILL_LOGS;

/**
 * What a clan has been through: the kills between clans, and which players created or joined which clans, read from
 * the logs.
 */
@CustomLog
@Singleton
public class ClanHistoryStore {

    private final Database database;
    private final LogRepository logRepository;

    @Inject
    ClanHistoryStore(Database database, LogRepository logRepository) {
        this.database = database;
        this.logRepository = logRepository;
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

    public CompletableFuture<List<UUID>> getPlayersByClan(long clanID) {
        return database.getAsyncDslContext().executeAsync(ctx -> {
            List<UUID> playerIDs = new ArrayList<>();

            List<CachedLog> logs = logRepository.getLogsWithContextAndAction(LogContext.CLAN, clanID + "", "CLAN_");
            logs.removeIf(cachedLog -> !cachedLog.getAction().equalsIgnoreCase("CLAN_CREATE")
                    && !cachedLog.getAction().equalsIgnoreCase("CLAN_JOIN"));

            logs.forEach(cachedLog -> {
                String playerID = cachedLog.getContext().get(LogContext.CLIENT);
                playerIDs.add(UUID.fromString(playerID));
            });

            return playerIDs;
        });
    }

    public Map<Long, String> getClansByPlayer(UUID playerID) {
        Map<Long, String> clans = new HashMap<>();

        List<CachedLog> logs = logRepository.getLogsWithContextAndAction(LogContext.CLIENT, playerID.toString(), "CLAN_");
        logs.removeIf(cachedLog -> !cachedLog.getAction().equalsIgnoreCase("CLAN_CREATE")
                && !cachedLog.getAction().equalsIgnoreCase("CLAN_JOIN"));

        logs.forEach(cachedLog -> {
            String clanName = cachedLog.getContext().get(LogContext.CLAN_NAME);
            String clanID = cachedLog.getContext().get(LogContext.CLAN);
            clans.put(Long.parseLong(clanID), clanName);
        });

        return clans;
    }
}
