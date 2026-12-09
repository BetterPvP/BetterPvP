package me.mykindos.betterpvp.progression;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Map;

/**
 * Everything the Progression plugin builds. Those of {@link ProgressionServices} are what other plugins may use from
 * Progression.
 */
@Singleton
@Component(dependencies = CoreServices.class, modules = ProgressionModule.class)
public interface ProgressionComponent extends ProgressionServices {

    Map<Class<?>, Provider<Feature>> features();

    @Component.Factory
    interface Factory {
        ProgressionComponent create(@BindsInstance Progression plugin, CoreServices core);
    }

}
