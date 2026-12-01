package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator;
import me.mykindos.betterpvp.core.world.site.Presence;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here.
 */
public interface GuiceOwnedServices {

    AnvilRecipeRegistry anvilRecipeRegistry();

    ImbuementRecipeRegistry imbuementRecipeRegistry();

    PlayerLocator playerLocator();

    Presence presence();

    SmartBlockFactory smartBlockFactory();

}
