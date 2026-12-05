package me.mykindos.betterpvp.champions;

import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;

/** Champions booted on its real component, see {@link PluginHarness}. */
public final class ChampionsHarness {

    private ChampionsHarness() {
    }

    /**
     * Champions with only {@code features} enabled. With none, nothing is enabled, and a test reaches the services it
     * needs through the component.
     */
    public static PluginHarness<Champions, ChampionsComponent> boot(Class<?>... features) {
        return builder(features).boot((plugin, core) -> DaggerChampionsComponent.factory().create(plugin, core),
                ChampionsComponent::features);
    }

    /**
     * Champions with only {@code features} enabled, on a component built from the same modules that also hands out
     * the bound sets, such as every {@link me.mykindos.betterpvp.champions.item.augment.SkillOverride}, and the
     * augment services tests reach into.
     */
    public static PluginHarness<Champions, ChampionsBindingsComponent> bootBindings(Class<?>... features) {
        return builder(features).boot((plugin, core) -> DaggerChampionsBindingsComponent.factory().create(plugin, core),
                ChampionsBindingsComponent::features);
    }

    private static PluginHarness.Builder<Champions> builder(Class<?>... features) {
        // Several skills build item views as they are created
        MockBukkitGaps.fillDefaultAttributeModifiers();
        return PluginHarness.of(Champions.class)
                .migrations("classpath:champions-migrations/postgres/", "champions")
                .translations("translations.champions")
                .only(features.length == 0 ? new Class<?>[]{NoFeature.class} : features);
    }

    /** Matches no feature, so {@link PluginHarness.Builder#only} enables none. */
    private static final class NoFeature {
    }

}
