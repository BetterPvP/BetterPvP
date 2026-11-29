package me.mykindos.betterpvp.shops;

import me.mykindos.betterpvp.core.framework.feature.PluginHarness;

/** Shops booted on its real component, see {@link PluginHarness}. */
public final class ShopsHarness {

    private ShopsHarness() {
    }

    public static PluginHarness<Shops, ShopsComponent> boot() {
        return PluginHarness.of(Shops.class)
                .migrations("classpath:shops-migrations/postgres/", "shops")
                .translations("translations.shops")
                .boot((plugin, core) -> DaggerShopsComponent.factory().create(plugin, core), ShopsComponent::features);
    }

}
