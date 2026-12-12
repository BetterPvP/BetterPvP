package me.mykindos.betterpvp.core.world.construction;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.construction.blueprint.StructureBlueprintItem;
import me.mykindos.betterpvp.core.world.construction.view.StructureViews;

/**
 * Construction: the structure blueprint item, blueprint placement sessions and the structure views players see.
 */
public final class ConstructionFeature extends BaseFeature {

    @Inject
    ConstructionFeature(BlueprintSessions blueprintSessions, StructureViews structureViews,
                        StructureBlueprintItem blueprint) {
        listen(blueprintSessions, structureViews);
        provide().items(blueprint);
    }
}
