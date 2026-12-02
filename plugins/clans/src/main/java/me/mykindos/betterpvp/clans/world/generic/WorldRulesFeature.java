package me.mykindos.betterpvp.clans.world.generic;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * How the world behaves for everyone: doors, sponges, the fast night, the baseline zones and the general world rules.
 */
public final class WorldRulesFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    WorldRulesFeature(WorldListener world, DoorListener doors, SpongeListener sponges,
                      DayNightCycleListener dayNight, WorldBaselineZones baselineZones) {
        this.listeners = List.of(world, doors, sponges, dayNight, baselineZones);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
