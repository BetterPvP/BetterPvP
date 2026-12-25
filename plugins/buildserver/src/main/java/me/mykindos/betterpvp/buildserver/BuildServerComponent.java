package me.mykindos.betterpvp.buildserver;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Singleton;

@Singleton
@Component(modules = AgonesModule.class)
interface BuildServerComponent {

    Arrivals arrivals();

    IdleStop idleStop();

    ServerLifecycle lifecycle();

    @Component.Factory
    interface Factory {
        BuildServerComponent create(@BindsInstance BuildServerPlugin plugin);
    }
}
