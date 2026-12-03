package me.mykindos.betterpvp.clans.world.whatsnew;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * The What's New NPC and its cutscene tour.
 */
public final class WhatsNewFeature implements Feature {

    @Inject
    WhatsNewFeature(WhatsNewNpc npc) {
        // The NPC registers its interaction when built, so taking it is all it needs
    }
}
