package me.mykindos.betterpvp.buildserver;

import dagger.BindsInstance;
import dagger.Component;
import dev.brauw.golem.api.Forma;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.placedmodel.ModelDrawer;
import me.mykindos.betterpvp.structure.SchematicFormat;

@Singleton
@Component(modules = AgonesModule.class)
interface BuildServerComponent {

    Arrivals arrivals();

    Autosave autosave();

    BuildCommand command();

    DatapointCatalog datapointCatalog();

    IdleStop idleStop();

    ServerLifecycle lifecycle();

    ModMessages modMessages();

    Movement movement();

    PlacedModels placedModels();

    PropModels propModels();

    Visits visits();

    WorldEditEntities worldEditEntities();

    @Component.Factory
    interface Factory {
        BuildServerComponent create(@BindsInstance BuildServerPlugin plugin, @BindsInstance BuildStore store,
                                    @BindsInstance AssetStore assets, @BindsInstance SchematicFormat structures,
                                    @BindsInstance Forma forma, @BindsInstance ModelDrawer drawer);
    }
}
