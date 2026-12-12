package me.mykindos.betterpvp.core.framework.feature;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import java.util.Map;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.block.SmartBlockModule;
import me.mykindos.betterpvp.core.block.data.manager.SmartBlockDataManager;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.command.loader.CoreCommandLoader;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerModule;
import me.mykindos.betterpvp.core.framework.metrics.ServerMetrics;
import me.mykindos.betterpvp.core.framework.net.NetModule;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeBootstrap;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketablesModule;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypeRegistry;
import me.mykindos.betterpvp.core.item.impl.ItemsModule;
import me.mykindos.betterpvp.core.item.impl.cannon.ammo.CannonAmmoModule;
import me.mykindos.betterpvp.core.playerstate.NetworkRosterModule;
import me.mykindos.betterpvp.core.world.site.PlacementModule;
import me.mykindos.betterpvp.core.world.site.storage.LocalSiteRecordImport;

/**
 * Core's Dagger component, and the {@link CoreServices} that plugins depend on. Beyond those it hands out only what
 * {@code Core} itself starts and stops, so it never grows provisions that nothing calls.
 */
@Singleton
@Component(modules = {
        CannonAmmoModule.class, CoreBindingsModule.class, CoreConfigModule.class, CoreFeaturesModule.class,
        ItemsModule.class, LedgerModule.class, NetModule.class, NetworkRosterModule.class, PlacementModule.class,
        SmartBlockModule.class, SocketablesModule.class})
public interface CoreComponent extends CoreServices {

    /** Core's own features, which {@code Core} enables at startup. */
    Map<Class<?>, Provider<Feature>> features();

    CoreCommandLoader coreCommandLoader();

    ImbuementRecipeBootstrap imbuementRecipeBootstrap();

    LocalSiteRecordImport localSiteRecordImport();

    RuleManager ruleManager();

    ServerLabel serverLabel();

    ServerMetrics serverMetrics();

    SmartBlockDataManager smartBlockDataManager();

    StatTypeRegistry statTypeRegistry();

    @Component.Factory
    interface Factory {
        CoreComponent create(@BindsInstance Core core);
    }

}
