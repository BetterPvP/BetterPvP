package me.mykindos.betterpvp.clans.world.camp.resource;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.camp.CampConfig;
import me.mykindos.betterpvp.clans.world.camp.storage.CampChest;
import me.mykindos.betterpvp.clans.world.camp.storage.ChestPoints;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where a camp's resource chests are and how much they hold. A resource chest is a Mapper point named
 * {@code resource_chest} captured in a structure's build, sitting on the chest block, so each stage of a structure
 * decides how many it has.
 * <p>
 * A structure's chests count once it has been built for the first time and while it stands, including while it is
 * advancing or being moved, since its storage stays usable then.
 */
@Singleton
public class ResourceChests {

    public static final String MARKER = "resource_chest";

    private final StructureCatalogue catalogue;
    private final SchematicService schematics;
    private final ChestPoints points;
    private final CampConfig config;
    private final Map<String, Integer> counts = new ConcurrentHashMap<>();

    @Inject
    ResourceChests(@NotNull StructureCatalogue catalogue, @NotNull SchematicService schematics,
                   @NotNull ChestPoints points, @NotNull CampConfig config) {
        this.catalogue = catalogue;
        this.schematics = schematics;
        this.points = points;
        this.config = config;
    }

    /** How much everything in {@code holding} can hold, across all resources together. */
    public int capacity(@NotNull Holding holding) {
        int chests = 0;
        for (PlacedStructure structure : holding.getStructures()) {
            if (counts(structure)) {
                chests += count(structure);
            }
        }
        return chests * config.getChestCapacity();
    }

    /** Every resource chest that counts in {@code holding}, structure by structure. */
    public @NotNull List<CampChest> chests(@NotNull Holding holding, @NotNull World world) {
        final List<CampChest> chests = new ArrayList<>();
        for (PlacedStructure structure : holding.getStructures()) {
            if (counts(structure)) {
                chests.addAll(points.find(world, structure, MARKER));
            }
        }
        return chests;
    }

    /** The structure whose resource chest {@code block} is, if it is one. */
    public @NotNull Optional<PlacedStructure> at(@NotNull Holding holding, @NotNull World world, @NotNull Block block) {
        return chests(holding, world).stream()
                .filter(chest -> chest.isAt(block))
                .map(CampChest::getStructure)
                .findFirst();
    }

    private int count(@NotNull PlacedStructure structure) {
        final String key = structure.getType() + ":" + structure.getStage();
        return counts.computeIfAbsent(key, unused -> catalogue.find(structure.getType())
                .flatMap(type -> schematics.load(type.stage(structure.getStage()).getSchematic()))
                .map(schematic -> (int) schematic.getRegions().stream()
                        .filter(region -> MARKER.equalsIgnoreCase(region.getName()))
                        .count())
                .orElse(0));
    }

    /** Whether a structure's chests count: once it has been built for the first time, and while it stands. */
    public static boolean counts(@NotNull PlacedStructure structure) {
        return structure.getCondition().isStanding();
    }
}
