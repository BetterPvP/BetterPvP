package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dev.brauw.golem.api.Forma;
import dev.brauw.golem.api.mob.Anima;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.chat.filter.impl.DatabaseFilterService;
import me.mykindos.betterpvp.core.chat.ignore.IIgnoreService;
import me.mykindos.betterpvp.core.chat.ignore.impl.DefaultIgnoreService;
import me.mykindos.betterpvp.core.database.connection.IDatabaseConnection;
import me.mykindos.betterpvp.core.database.connection.PostgresDatabaseConnection;
import me.mykindos.betterpvp.core.framework.agones.AgonesSdk;
import me.mykindos.betterpvp.core.framework.agones.GameServerSdk;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRules;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRulesImpl;
import me.mykindos.betterpvp.core.framework.blockbreak.packet.BlockBreakProgressService;
import me.mykindos.betterpvp.core.framework.blockbreak.packet.BlockBreakProgressServiceImpl;
import me.mykindos.betterpvp.core.framework.blockbreak.resolver.BlockBreakResolver;
import me.mykindos.betterpvp.core.framework.blockbreak.resolver.DefaultBlockBreakResolver;
import me.mykindos.betterpvp.core.framework.release.DatabaseReleaseMarkers;
import me.mykindos.betterpvp.core.framework.release.ReleaseMarkers;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.server.BusCrossServerMessageService;
import me.mykindos.betterpvp.core.framework.server.CrossServerMessageService;
import me.mykindos.betterpvp.core.menu.dialog.BukkitDialogScheduler;
import me.mykindos.betterpvp.core.menu.dialog.DialogScheduler;
import me.mykindos.betterpvp.core.menu.dialog.DialogSender;
import me.mykindos.betterpvp.core.menu.dialog.PaperDialogSender;
import me.mykindos.betterpvp.core.resourcepack.DatabasePackReleaseStore;
import me.mykindos.betterpvp.core.resourcepack.PackReleaseStore;
import me.mykindos.betterpvp.core.world.excursion.Excursions;
import me.mykindos.betterpvp.core.world.excursion.NetworkExcursions;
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
import org.bukkit.Bukkit;

import java.util.Objects;
import java.util.Optional;

/**
 * How Dagger builds the core services that have no injected constructor: each interface from its implementation,
 * the role gate and Agones SDK from this server's environment, and Golem from the services plugins register.
 */
@Module
interface CoreBindingsModule {

    /** Golem's mobs, which not every server has on. */
    @Provides
    static Optional<Anima> anima() {
        return Optional.ofNullable(Bukkit.getServicesManager().load(Anima.class));
    }

    @Binds
    BlockBreakProgressService blockBreakProgressService(BlockBreakProgressServiceImpl service);

    @Binds
    BlockBreakResolver blockBreakResolver(DefaultBlockBreakResolver resolver);

    @Binds
    CrossServerMessageService crossServerMessageService(BusCrossServerMessageService service);

    @Binds
    DialogScheduler dialogScheduler(BukkitDialogScheduler scheduler);

    @Binds
    DialogSender dialogSender(PaperDialogSender sender);

    @Binds
    Excursions excursions(NetworkExcursions excursions);

    /** Golem registers this when it enables, which is after Core, so it can only be asked for later. */
    @Provides
    static Forma forma() {
        return Objects.requireNonNull(Bukkit.getServicesManager().load(Forma.class), "Golem isn't running, or its models module is off");
    }

    @Provides
    @Singleton
    static GameServerSdk gameServerSdk() {
        return AgonesSdk.fromEnvironment(System.getenv());
    }

    @Binds
    GlobalBlockBreakRules globalBlockBreakRules(GlobalBlockBreakRulesImpl rules);

    @Binds
    IDatabaseConnection databaseConnection(PostgresDatabaseConnection connection);

    @Binds
    IFilterService filterService(DatabaseFilterService service);

    @Binds
    IIgnoreService ignoreService(DefaultIgnoreService service);

    @Binds
    PackReleaseStore packReleaseStore(DatabasePackReleaseStore store);

    @Binds
    PlayerWhereabouts playerWhereabouts(LocalPlayerWhereabouts whereabouts);

    @Binds
    ReleaseMarkers releaseMarkers(DatabaseReleaseMarkers markers);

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
