package me.mykindos.betterpvp.clans;

import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.inventory.InvUI;
import me.mykindos.betterpvp.core.loot.serialization.LootEntryRegistry;

/** Clans booted on its real component, see {@link PluginHarness}. */
public final class ClansHarness {

    private static boolean invUiReady;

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
                .boot((plugin, core) -> DaggerClansComponent.factory().create(plugin, core), ClansComponent::features);
        windowsKnowAPlugin(harness.getPlugin());
        return harness;
    }

    /**
     * A menu window needs InvUI to know a plugin, which it can't find outside a server. InvUI takes one only once per
     * run, and only uses it to name the key windows tag their items with, so the first harness's plugin serves them all.
     */
    private static synchronized void windowsKnowAPlugin(Clans plugin) {
        if (!invUiReady) {
            InvUI.getInstance().setPlugin(plugin);
            invUiReady = true;
        }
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
