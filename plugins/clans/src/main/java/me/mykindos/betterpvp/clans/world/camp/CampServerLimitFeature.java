package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;

/**
 * A camp server's player limit, sized for every camp it holds.
 */
@RunsOn(value = ServerRole.CAMP, onAll = false)
public final class CampServerLimitFeature extends BaseFeature {

    @Inject
    CampServerLimitFeature(CampServerLimit campServerLimit) {
        listen(campServerLimit);
    }

}
