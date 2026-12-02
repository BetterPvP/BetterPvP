package me.mykindos.betterpvp.core.world.construction;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.construction.blueprint.StructureBlueprintItem;
import me.mykindos.betterpvp.core.world.construction.view.StructureViews;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Construction: the structure blueprint item, blueprint placement sessions and the structure views players see.
 */
public final class ConstructionFeature implements Feature {

    private final BlueprintSessions blueprintSessions;
    private final StructureViews structureViews;
    private final StructureBlueprintItem blueprint;

    @Inject
    ConstructionFeature(BlueprintSessions blueprintSessions, StructureViews structureViews,
                        StructureBlueprintItem blueprint) {
        this.blueprintSessions = blueprintSessions;
        this.structureViews = structureViews;
        this.blueprint = blueprint;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(blueprintSessions, structureViews);
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(blueprint).build();
    }
}
