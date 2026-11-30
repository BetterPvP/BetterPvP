package me.mykindos.betterpvp.clans.clans.repository;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import org.jetbrains.annotations.NotNull;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class RepositoryFixtures {

    private RepositoryFixtures() {
    }

    public static @NotNull ClanRepository clanRepository(@NotNull Database database,
                                                         @NotNull PropertyMapper propertyMapper,
                                                         @NotNull LogRepository logRepository) {
        return new ClanRepository(database, propertyMapper, logRepository, clanMemberStore(database));
    }

    public static @NotNull ClanMemberStore clanMemberStore(@NotNull Database database) {
        return new ClanMemberStore(database);
    }

    public static @NotNull ClanRelationStore clanRelationStore(@NotNull Database database) {
        return new ClanRelationStore(database);
    }

    public static @NotNull ClanTerritoryStore clanTerritoryStore(@NotNull Database database) {
        return new ClanTerritoryStore(database);
    }

    public static @NotNull ClanInsuranceStore clanInsuranceStore(@NotNull Database database) {
        return new ClanInsuranceStore(database);
    }

    public static @NotNull ClanPillageStore clanPillageStore(@NotNull Database database) {
        return new ClanPillageStore(database);
    }

}
