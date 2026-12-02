package me.mykindos.betterpvp.core.block;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.block.custom.NoteBlockStates;
import me.mykindos.betterpvp.core.block.custom.PackSmartBlockInteractionService;
import me.mykindos.betterpvp.core.block.listener.SmartBlockChunkListener;
import me.mykindos.betterpvp.core.block.listener.SmartBlockInteractionListener;
import me.mykindos.betterpvp.core.block.listener.SmartBlockRemovalListener;
import me.mykindos.betterpvp.core.block.listener.SmartBlockTicker;
import me.mykindos.betterpvp.core.block.listener.SmartBlockWorldListener;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Smart blocks in the world: their note block states, placing and using them, loading and saving their data with
 * chunks and worlds, ticking them and removing them when broken.
 */
public final class SmartBlocksFeature implements Feature {

    private final List<Listener> listeners;
    private final SmartBlockTicker ticker;

    @Inject
    SmartBlocksFeature(NoteBlockStates noteBlockStates, PackSmartBlockInteractionService interactions,
                       SmartBlockChunkListener chunks, SmartBlockInteractionListener interactionListener,
                       SmartBlockRemovalListener removals, SmartBlockTicker ticker, SmartBlockWorldListener worlds) {
        this.listeners = List.of(noteBlockStates, interactions, chunks, interactionListener, removals, worlds);
        this.ticker = ticker;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(ticker);
    }
}
