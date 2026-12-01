package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;

/**
 * Core services of the item lane (items, blocks, recipes, metals, repair, interactions and clients) that Guice still
 * builds, which {@link CoreComponent} takes from Guice. Each lane adds its own here, one default method per service in
 * type-name order, and removes it when the service moves to Dagger.
 */
public interface GuiceOwnedItem {

    /** Core's Guice injector's instance of {@code type}. */
    <T> T guiceInstance(Class<T> type);

    default AnvilRecipeRegistry anvilRecipeRegistry() {
        return guiceInstance(AnvilRecipeRegistry.class);
    }

    default ImbuementRecipeRegistry imbuementRecipeRegistry() {
        return guiceInstance(ImbuementRecipeRegistry.class);
    }

    default SmartBlockFactory smartBlockFactory() {
        return guiceInstance(SmartBlockFactory.class);
    }

}
