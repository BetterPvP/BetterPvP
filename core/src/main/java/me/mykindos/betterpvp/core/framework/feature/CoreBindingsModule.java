package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.database.connection.IDatabaseConnection;
import me.mykindos.betterpvp.core.database.connection.PostgresDatabaseConnection;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRules;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRulesImpl;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.menu.dialog.BukkitDialogScheduler;
import me.mykindos.betterpvp.core.menu.dialog.DialogScheduler;
import me.mykindos.betterpvp.core.menu.dialog.DialogSender;
import me.mykindos.betterpvp.core.menu.dialog.PaperDialogSender;
import me.mykindos.betterpvp.core.world.site.DatabaseResidencyStore;
import me.mykindos.betterpvp.core.world.site.DatabaseSiteInstanceStore;
import me.mykindos.betterpvp.core.world.site.LocalPlayerWhereabouts;
import me.mykindos.betterpvp.core.world.site.PlayerWhereabouts;
import me.mykindos.betterpvp.core.world.site.PolarWorldLoader;
import me.mykindos.betterpvp.core.world.site.ResidencyStore;
import me.mykindos.betterpvp.core.world.site.SiteInstanceStore;
import me.mykindos.betterpvp.core.world.site.SlimeWorldLoader;
import me.mykindos.betterpvp.core.world.site.storage.DatabaseSiteStorage;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;

/**
 * How Dagger builds the core services that have no injected constructor: each interface from its implementation,
 * and the role gate from this server's environment.
 */
@Module
interface CoreBindingsModule {

    @Binds
    DialogScheduler dialogScheduler(BukkitDialogScheduler scheduler);

    @Binds
    DialogSender dialogSender(PaperDialogSender sender);

    @Binds
    GlobalBlockBreakRules globalBlockBreakRules(GlobalBlockBreakRulesImpl rules);

    @Binds
    IDatabaseConnection databaseConnection(PostgresDatabaseConnection connection);

    @Binds
    PlayerWhereabouts playerWhereabouts(LocalPlayerWhereabouts whereabouts);

    @Binds
    ResidencyStore residencyStore(DatabaseResidencyStore store);

    @Provides
    @Singleton
    static RoleGate roleGate() {
        return RoleGate.current();
    }

    @Binds
    SiteInstanceStore siteInstanceStore(DatabaseSiteInstanceStore store);

    @Binds
    SiteStorage siteStorage(DatabaseSiteStorage storage);

    @Binds
    SlimeWorldLoader slimeWorldLoader(PolarWorldLoader loader);

}
