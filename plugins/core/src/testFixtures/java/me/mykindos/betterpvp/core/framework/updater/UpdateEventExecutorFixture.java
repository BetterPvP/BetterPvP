package me.mykindos.betterpvp.core.framework.updater;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;

/** Builds the update-event scheduler for tests outside its package, since only Dagger builds it in the plugin. */
public final class UpdateEventExecutorFixture {

    private UpdateEventExecutorFixture() {
    }

    public static UpdateEventExecutor create(Core core, TypedConfig<UpdaterConfig> config) {
        return new UpdateEventExecutor(core, config);
    }
}
