package me.mykindos.betterpvp.shops;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Map;

/**
 * Everything the Shops plugin builds. Those of {@link ShopsServices} are what other plugins may use from Shops.
 */
@Singleton
@Component(dependencies = CoreServices.class, modules = ShopsModule.class)
public interface ShopsComponent extends ShopsServices {

    Map<Class<?>, Provider<Feature>> features();

    @Component.Factory
    interface Factory {
        ShopsComponent create(@BindsInstance Shops plugin, CoreServices core);
    }

}
