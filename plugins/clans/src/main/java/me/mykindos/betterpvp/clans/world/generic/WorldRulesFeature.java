package me.mykindos.betterpvp.clans.world.generic;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * How the world behaves for everyone: doors, sponges, the fast night, the baseline zones and the general world rules.
 */
public final class WorldRulesFeature extends BaseFeature {

    @Inject
    WorldRulesFeature(WorldListener world, DoorListener doors, SpongeListener sponges,
                      DayNightCycleListener dayNight, WorldBaselineZones baselineZones) {
        listen(world, doors, sponges, baselineZones);
        tick(dayNight);
    }
}
