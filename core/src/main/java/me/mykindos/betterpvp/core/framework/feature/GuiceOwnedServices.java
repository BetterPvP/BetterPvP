package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.item.purity.distribution.PurityDistributionRegistry;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveRegistry;
import me.mykindos.betterpvp.core.world.site.Presence;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here.
 */
public interface GuiceOwnedServices {

    AnvilRecipeRegistry anvilRecipeRegistry();

    ImbuementRecipeRegistry imbuementRecipeRegistry();

    Presence presence();

    PurityDistributionRegistry purityDistributionRegistry();

    QuestPrimitiveRegistry questPrimitiveRegistry();

    SmartBlockFactory smartBlockFactory();

}
