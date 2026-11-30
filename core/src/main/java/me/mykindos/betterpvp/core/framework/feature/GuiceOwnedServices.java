package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.item.impl.ability.EndlessQuiverAbility;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here.
 */
public interface GuiceOwnedServices {

    AnvilRecipeRegistry anvilRecipeRegistry();

    EndlessQuiverAbility endlessQuiverAbility();

    IFilterService filterService();

    ImbuementRecipeRegistry imbuementRecipeRegistry();

}
