package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.loot.serialization.LootEntryRegistry;

/** Clans booted on its real component, see {@link PluginHarness}. */
public final class ClansHarness {

    private ClansHarness() {
    }

    /**
     * Clans with only {@code features} enabled. With none, nothing is enabled, and a test reaches the services it needs
     * through the component.
     */
    public static PluginHarness<Clans, ClansComponent> boot(Class<?>... features) {
        // Clans registers these as it loads, and the registry outlives each test's server
        LootEntryRegistry.unregister("given_clan_energy");
        LootEntryRegistry.unregister("dropped_clan_energy");
        return PluginHarness.of(Clans.class)
                .migrations("classpath:clans-migrations/postgres/", "clans")
                .translations("translations.clans")
                .only(features.length == 0 ? new Class<?>[]{NoFeature.class} : features)
                .boot((plugin, core) -> DaggerClansComponent.factory().create(plugin, core), ClansComponent::features);
    }

    /** Matches no feature, so {@link PluginHarness.Builder#only} enables none. */
    private static final class NoFeature {
    }

}
