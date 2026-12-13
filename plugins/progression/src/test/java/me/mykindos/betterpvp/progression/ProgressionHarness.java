package me.mykindos.betterpvp.progression;

import me.mykindos.betterpvp.core.framework.feature.PluginHarness;

/** Progression booted on its real component, see {@link PluginHarness}. */
public final class ProgressionHarness {

    private ProgressionHarness() {
    }

    /** Progression with only {@code features} enabled, alongside the profile handling every profession uses. */
    public static PluginHarness<Progression, ProgressionComponent> boot(Class<?>... features) {
        return PluginHarness.of(Progression.class)
                .only(ProgressionFeature.class)
                .only(features)
                .migrations("classpath:progression-migrations/postgres/", "progression")
                .translations("translations.progression")
                .boot((plugin, core) -> DaggerProgressionComponent.factory().create(plugin, core), component -> {
                    // As the plugin does, fish items exist before the fishing feature loads its loot
                    component.fishBootstrap().register();
                    return component.features();
                });
    }

}
