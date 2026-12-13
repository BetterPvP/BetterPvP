package me.mykindos.betterpvp.core.block.impl;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.block.impl.anvil.Anvil;
import me.mykindos.betterpvp.core.block.impl.anvil.AnvilItem;
import me.mykindos.betterpvp.core.block.impl.imbuement.ImbuementPedestal;
import me.mykindos.betterpvp.core.block.impl.imbuement.ImbuementPedestalItem;
import me.mykindos.betterpvp.core.block.impl.smelter.Smelter;
import me.mykindos.betterpvp.core.block.impl.smelter.SmelterItem;
import me.mykindos.betterpvp.core.block.impl.workbench.Workbench;
import me.mykindos.betterpvp.core.block.impl.workbench.WorkbenchItem;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Core's crafting stations: the anvil, imbuement pedestal, smelter and workbench, each as a smart block and the item
 * that places it, with the recipe that makes the item.
 */
public final class CoreBlocksFeature extends BaseFeature {

    @Inject
    CoreBlocksFeature(Anvil anvil, AnvilItem anvilItem, ImbuementPedestal pedestal, ImbuementPedestalItem pedestalItem,
                      Smelter smelter, SmelterItem smelterItem, Workbench workbench, WorkbenchItem workbenchItem) {
        provide()
                .smartBlocks(anvil, pedestal, smelter, workbench)
                .items(anvilItem, pedestalItem, smelterItem, workbenchItem);
        listen(workbench);
    }
}
