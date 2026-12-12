package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.loot.serialization.LootEntryRegistry;

import java.util.Optional;

/** Clans booted on its real component, see {@link PluginHarness}. */
public final class ClansHarness {

    private ClansHarness() {
    }

    /**
     * Clans with only {@code features} enabled. With none, nothing is enabled, and a test reaches the services it needs
     * through the component.
     */
    public static PluginHarness<Clans, ClansComponent> boot(Class<?>... features) {
        return boot(builder(), features);
    }

    /** Clans set up by {@code builder}, for a test that hands it core services of its own. */
    public static PluginHarness<Clans, ClansComponent> boot(PluginHarness.Builder<Clans> builder, Class<?>... features) {
        final PluginHarness<Clans, ClansComponent> harness = builder
                .only(features.length == 0 ? new Class<?>[]{NoFeature.class} : features)
                .boot((plugin, core) -> DaggerClansComponent.factory().create(plugin, core,
                        Optional.empty(), Optional.empty(), Optional.empty()), ClansComponent::features);
        MenuWindows.open();
        return harness;
    }

    /** Clans' migrations and translations, ready for a test to add services to. */
    public static PluginHarness.Builder<Clans> builder() {
        // Clans registers these as it loads, and the registry outlives each test's server
        LootEntryRegistry.unregister("given_clan_energy");
        LootEntryRegistry.unregister("dropped_clan_energy");
        return PluginHarness.of(Clans.class)
                .migrations("classpath:clans-migrations/postgres/", "clans")
                .translations("translations.clans");
    }

    /** Matches no feature, so {@link PluginHarness.Builder#only} enables none. */
    private static final class NoFeature {
    }

}
