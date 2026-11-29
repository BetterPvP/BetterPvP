package me.mykindos.betterpvp.clans.world.mine;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The training mine's NPC, which hands out the starter pickaxe and trades ore for a kit.
 */
public final class TrainingMineFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    TrainingMineFeature(TrainingMineNpc npc) {
        this.listeners = List.of(npc);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
