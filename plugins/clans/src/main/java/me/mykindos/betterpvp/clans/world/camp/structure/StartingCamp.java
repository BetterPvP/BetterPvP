package me.mykindos.betterpvp.clans.world.camp.structure;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureType;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.datapoint.RegionTags;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.structure.BlockTransform;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * What a new camp starts with. A camp whose holding is still empty when its world opens is given one structure at
 * every {@code camp_start} marker the skin has: a perspective point tagged {@code structure:<id>}, facing the way the
 * structure should face. Something that starts broken, the Dock, is given broken.
 * <p>
 * Runs before the camp's structures are drawn, so the new ones are drawn with the rest.
 */
@Singleton
@CustomLog
public class StartingCamp implements WorldContent {

    public static final String MARKER = "camp_start";

    private final ConstructionService construction;
    private final ConstructionSites sites;
    private final StructureCatalogue catalogue;
    private final SchematicService schematics;

    @Inject
    StartingCamp(@NotNull ConstructionService construction, @NotNull ConstructionSites sites,
                 @NotNull StructureCatalogue catalogue,
                 @NotNull SchematicService schematics) {
        this.construction = construction;
        this.sites = sites;
        this.catalogue = catalogue;
        this.schematics = schematics;
    }

    @Override
    public void install(@NotNull World world, @NotNull RegionIndex regions, @NotNull WorldContentScope scope) {
        sites.worksite(world)
                .filter(worksite -> worksite.getHolding().getStructures().isEmpty())
                .ifPresent(worksite -> {
                    for (PerspectiveRegion marker : regions.find(MARKER, PerspectiveRegion.class)) {
                        final String id = RegionTags.of(marker).getString("structure", "");
                        final Optional<StructureType> type = catalogue.find(id);
                        if (type.isEmpty()) {
                            log.warn("A {} marker in '{}' names unknown structure '{}'", MARKER, world.getName(), id)
                                    .submit();
                            continue;
                        }
                        construction.grant(worksite, type.get(), position(type.get(), marker),
                                type.get().getFlags().initialCondition());
                    }
                });
    }

    /** Where the marker puts the structure, turned from the way its build was saved to the way the marker faces. */
    private @NotNull StructurePosition position(@NotNull StructureType type, @NotNull PerspectiveRegion marker) {
        final float savedYaw = schematics.load(type.getBuild().getSchematic())
                .map(schematic -> schematic.getAnchorYaw())
                .orElse(0f);
        return StructurePosition.of(marker.getLocation(),
                BlockTransform.quarterTurnsBetween(savedYaw, marker.getLocation().getYaw()));
    }
}
