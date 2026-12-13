package me.mykindos.betterpvp.core.framework.blocktag;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Marking the blocks players place, and clearing the mark when the block changes.
 */
public final class BlockTaggingFeature extends BaseFeature {

    @Inject
    BlockTaggingFeature(BlockTaggingListener blockTaggingListener) {
        listen(blockTaggingListener);
    }
}
