package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here.
 */
public interface GuiceOwnedServices {

    AnvilRecipeRegistry anvilRecipeRegistry();

    IFilterService filterService();

    ImbuementRecipeRegistry imbuementRecipeRegistry();

    SmartBlockFactory smartBlockFactory();

}
