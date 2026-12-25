package me.mykindos.betterpvp.buildserver;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Singleton;

@Singleton
@Component(modules = AgonesModule.class)
interface BuildServerComponent {

    Arrivals arrivals();

    Autosave autosave();

    BuildCommand command();

    IdleStop idleStop();

    ServerLifecycle lifecycle();

    ModMessages modMessages();

    Visits visits();

    @Component.Factory
    interface Factory {
        BuildServerComponent create(@BindsInstance BuildServerPlugin plugin, @BindsInstance BuildStore store,
                                    @BindsInstance AssetStore assets);
    }
}
