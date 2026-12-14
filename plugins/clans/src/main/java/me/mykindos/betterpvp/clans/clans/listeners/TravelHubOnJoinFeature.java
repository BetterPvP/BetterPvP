package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;

/**
 * The travel hub a joining player picks a spawn from. Only the all-in-one server needs it, since the network routes
 * joining players itself.
 */
@RunsOn({})
public final class TravelHubOnJoinFeature extends BaseFeature {

    @Inject
    TravelHubOnJoinFeature(TravelHubOnJoinListener travelHubOnJoinListener) {
        listen(travelHubOnJoinListener);
    }

}
