package me.mykindos.betterpvp.core.command.commands.admin.zone;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * {@code /zone}: listing zones, and managing players' zone discoveries.
 */
public final class ZoneCommandsFeature extends BaseFeature {

    @Inject
    ZoneCommandsFeature(ZoneCommand zone) {
        command(zone);
    }
}
