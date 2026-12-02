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
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Core's crafting stations: the anvil, imbuement pedestal, smelter and workbench, each as a smart block and the item
 * that places it, with the recipe that makes the item.
 */
public final class CoreBlocksFeature implements Feature {

    private final FeatureContent content;
    private final List<Listener> listeners;

    @Inject
    CoreBlocksFeature(Anvil anvil, AnvilItem anvilItem, ImbuementPedestal pedestal, ImbuementPedestalItem pedestalItem,
                      Smelter smelter, SmelterItem smelterItem, Workbench workbench, WorkbenchItem workbenchItem) {
        this.content = FeatureContent.builder()
                .smartBlocks(anvil, pedestal, smelter, workbench)
                .items(anvilItem, pedestalItem, smelterItem, workbenchItem)
                .build();
        this.listeners = List.of(workbench);
    }

    /** The workbench watches clicks and drops in its own crafting menu. */
    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public FeatureContent content() {
        return content;
    }
}
