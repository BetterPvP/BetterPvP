package me.mykindos.betterpvp.core.framework.feature;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import java.util.Map;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.block.SmartBlockModule;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerModule;
import me.mykindos.betterpvp.core.framework.net.NetModule;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketablesModule;
import me.mykindos.betterpvp.core.item.impl.ItemsModule;
import me.mykindos.betterpvp.core.item.impl.cannon.ammo.CannonAmmoModule;
import me.mykindos.betterpvp.core.playerstate.NetworkRosterModule;
import me.mykindos.betterpvp.core.world.site.PlacementModule;

/**
 * Core's Dagger component, and the {@link CoreServices} that plugins depend on. It builds its services itself, apart
 * from those {@link GuiceOwnedServices} supplies.
 */
@Singleton
@Component(dependencies = GuiceOwnedServices.class, modules = {
        CannonAmmoModule.class, CoreBindingsModule.class, CoreConfigModule.class, CoreFeaturesModule.class,
        ItemsModule.class, LedgerModule.class, NetModule.class, NetworkRosterModule.class, PlacementModule.class,
        SmartBlockModule.class, SocketablesModule.class})
public interface CoreComponent extends CoreServices, CoreItemProvisions, CoreSystemProvisions, CoreWorldProvisions {

    /** Core's own features, which {@code Core} enables before its classpath scans. */
    Map<Class<?>, Provider<Feature>> features();

    @Component.Factory
    interface Factory {
        CoreComponent create(@BindsInstance Core core, GuiceOwnedServices guice);
    }

}
