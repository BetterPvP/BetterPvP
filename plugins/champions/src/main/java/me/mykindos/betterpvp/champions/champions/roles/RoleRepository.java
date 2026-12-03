package me.mykindos.betterpvp.champions.champions.roles;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.database.Database;

import static me.mykindos.betterpvp.champions.database.jooq.Tables.CHAMPIONS_KILLDEATH_DATA;

@Singleton
@CustomLog
public class RoleRepository {

    private final Database database;

    @Inject
    RoleRepository(Database database) {
        this.database = database;
    }


    public void saveKillDeathData(Role killed, Role killer) {
        String killedRoleName = killed == null ? "NONE" : killed.name();
        String killerRoleName = killer == null ? "NONE" : killer.name();

        String killKey = killerRoleName + "_VS_" + killedRoleName;
        String deathKey = killedRoleName + "_VS_" + killerRoleName;

        database.getAsyncDslContext().executeAsyncVoid(ctx -> {
            // Insert/update kill data
            ctx.insertInto(CHAMPIONS_KILLDEATH_DATA)
                    .set(CHAMPIONS_KILLDEATH_DATA.MATCHUP, killKey)
                    .set(CHAMPIONS_KILLDEATH_DATA.METRIC, "Kills")
                    .set(CHAMPIONS_KILLDEATH_DATA.VALUE, 1)
                    .onConflict(CHAMPIONS_KILLDEATH_DATA.MATCHUP, CHAMPIONS_KILLDEATH_DATA.METRIC)
                    .doUpdate()
                    .set(CHAMPIONS_KILLDEATH_DATA.VALUE, CHAMPIONS_KILLDEATH_DATA.VALUE.plus(1))
                    .execute();

            // Insert/update death data
            ctx.insertInto(CHAMPIONS_KILLDEATH_DATA)
                    .set(CHAMPIONS_KILLDEATH_DATA.MATCHUP, deathKey)
                    .set(CHAMPIONS_KILLDEATH_DATA.METRIC, "Deaths")
                    .set(CHAMPIONS_KILLDEATH_DATA.VALUE, 1)
                    .onConflict(CHAMPIONS_KILLDEATH_DATA.MATCHUP, CHAMPIONS_KILLDEATH_DATA.METRIC)
                    .doUpdate()
                    .set(CHAMPIONS_KILLDEATH_DATA.VALUE, CHAMPIONS_KILLDEATH_DATA.VALUE.plus(1))
                    .execute();
        }).exceptionally(ex -> {
            log.error("Failed to save kill/death data for roles: {} vs {}", killerRoleName, killedRoleName, ex).submit();
            return null;
        });
    }
}
