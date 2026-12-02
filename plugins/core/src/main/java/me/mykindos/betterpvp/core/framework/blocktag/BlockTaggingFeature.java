package me.mykindos.betterpvp.core.framework.blocktag;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Marking the blocks players place, and clearing the mark when the block changes.
 */
public final class BlockTaggingFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    BlockTaggingFeature(BlockTaggingListener blockTaggingListener) {
        this.listeners = List.of(blockTaggingListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
