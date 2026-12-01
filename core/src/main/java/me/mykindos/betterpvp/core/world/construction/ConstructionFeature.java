package me.mykindos.betterpvp.core.world.construction;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.construction.view.StructureViews;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Construction: blueprint placement sessions and the structure views players see.
 */
public final class ConstructionFeature implements Feature {

    private final BlueprintSessions blueprintSessions;
    private final StructureViews structureViews;

    @Inject
    ConstructionFeature(BlueprintSessions blueprintSessions, StructureViews structureViews) {
        this.blueprintSessions = blueprintSessions;
        this.structureViews = structureViews;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(blueprintSessions, structureViews);
    }
}
