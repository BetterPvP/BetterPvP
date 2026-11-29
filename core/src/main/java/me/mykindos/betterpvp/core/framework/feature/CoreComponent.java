package me.mykindos.betterpvp.core.framework.feature;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;

/**
 * Core's Dagger component, and the {@link CoreServices} that plugins depend on. It builds its services itself, apart
 * from those {@link GuiceOwnedServices} supplies.
 */
@Singleton
@Component(dependencies = GuiceOwnedServices.class)
public interface CoreComponent extends CoreServices {

    @Component.Factory
    interface Factory {
        CoreComponent create(@BindsInstance Core core, GuiceOwnedServices guice);
    }

}
