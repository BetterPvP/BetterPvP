package me.mykindos.betterpvp.core.command.commands.admin.zone;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * {@code /zone}: listing zones, and managing players' zone discoveries.
 */
public final class ZoneCommandsFeature implements Feature {

    private final ZoneCommand zone;

    @Inject
    ZoneCommandsFeature(ZoneCommand zone) {
        this.zone = zone;
    }

    @Override
    public Collection<Command> commands() {
        return List.of(zone);
    }
}
