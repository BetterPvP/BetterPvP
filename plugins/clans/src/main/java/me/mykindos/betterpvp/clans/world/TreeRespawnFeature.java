package me.mykindos.betterpvp.clans.world;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Trees grow back in wilderness chunks, one chunk at a time, and {@code /treerespawn} lets staff inspect and steer it.
 */
public final class TreeRespawnFeature extends BaseFeature {

    @Inject
    TreeRespawnFeature(TreeRespawnListener listener, TreeRespawnCommand command) {
        tick(listener);
        command(command);
    }

}
