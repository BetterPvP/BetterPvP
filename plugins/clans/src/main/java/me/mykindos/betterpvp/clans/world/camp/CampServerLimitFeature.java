package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * A camp server's player limit, sized for every camp it holds.
 */
@RunsOn(ServerRole.CAMP)
public final class CampServerLimitFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    CampServerLimitFeature(CampServerLimit campServerLimit) {
        this.listeners = List.of(campServerLimit);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
