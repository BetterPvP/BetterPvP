package me.mykindos.betterpvp.buildserver;

import dagger.Module;
import dagger.Provides;
import jakarta.inject.Singleton;

@Module
interface AgonesModule {

    @Provides
    @Singleton
    static AgonesSidecar sidecar(BuildServerPlugin plugin) {
        return new AgonesSidecar(System.getenv("AGONES_SDK_HTTP_PORT"), plugin.getSLF4JLogger());
    }
}
