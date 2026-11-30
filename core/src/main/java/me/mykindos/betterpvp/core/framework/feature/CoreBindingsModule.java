package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import me.mykindos.betterpvp.core.database.connection.IDatabaseConnection;
import me.mykindos.betterpvp.core.database.connection.PostgresDatabaseConnection;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRules;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRulesImpl;
import me.mykindos.betterpvp.core.world.site.storage.DatabaseSiteStorage;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;

/**
 * The implementation Dagger builds for each core interface that has moved off Guice.
 */
@Module
interface CoreBindingsModule {

    @Binds
    GlobalBlockBreakRules globalBlockBreakRules(GlobalBlockBreakRulesImpl rules);

    @Binds
    IDatabaseConnection databaseConnection(PostgresDatabaseConnection connection);

    @Binds
    SiteStorage siteStorage(DatabaseSiteStorage storage);

}
