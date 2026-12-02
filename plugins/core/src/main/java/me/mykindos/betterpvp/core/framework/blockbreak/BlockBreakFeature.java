package me.mykindos.betterpvp.core.framework.blockbreak;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRulesImpl;
import me.mykindos.betterpvp.core.framework.blockbreak.packet.BlockBreakProgressServiceImpl;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Block breaking driven by the server: every dig session, ticked and animated for the player until the block breaks,
 * and the per-player rules that sit on top of the held tool's own.
 */
public final class BlockBreakFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    BlockBreakFeature(BlockBreakProgressServiceImpl blockBreakProgressServiceImpl,
            GlobalBlockBreakRulesImpl globalBlockBreakRulesImpl) {
        this.listeners = List.of(blockBreakProgressServiceImpl, globalBlockBreakRulesImpl);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
