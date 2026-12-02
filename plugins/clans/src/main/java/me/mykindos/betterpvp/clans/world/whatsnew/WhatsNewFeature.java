package me.mykindos.betterpvp.clans.world.whatsnew;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The What's New NPC and its cutscene tour.
 */
public final class WhatsNewFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    WhatsNewFeature(WhatsNewNpc npc) {
        this.listeners = List.of(npc);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
