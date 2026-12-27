package me.mykindos.betterpvp.clans.world.camp.structure;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.camp.CampConfig;
import me.mykindos.betterpvp.clans.world.camp.CampConstruction;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureFlags;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Every structure a camp can have, registered into the construction catalogue.
 * <p>
 * The Great Hall, Barracks and Dock are never demolished, and the Dock never moves because each skin decides where it
 * sits. The Dock starts broken, so repairing it is a new clan's first job.
 * <p>
 * Everything from the Carpenter on only stands in the camp for now. None of them does anything yet.
 */
@Singleton
public class CampStructures {

    public static final String BARRACKS = "barracks";
    public static final String DOCK = "dock";
    public static final String WORKSHOP = "workshop";
    public static final String STOREHOUSE = "storehouse";
    public static final String CARPENTER = "carpenter";
    public static final String TRAINING_GROUNDS = "training_grounds";
    public static final String FISHERY = "fishery";
    public static final String GRANARY = "granary";
    public static final String MILL = "mill";
    public static final String TANNERY = "tannery";
    public static final String TRADE_POST = "trade_post";
    public static final String FORGE = "forge";
    public static final String TREASURY = "treasury";
    public static final String ARMORY = "armory";
    public static final String BANNER_STAND = "banner_stand";
    public static final String WAYSTONE = "waystone";
    public static final String WAR_TABLE = "war_table";
    public static final String AUCTION_HOUSE = "auction_house";
    public static final String WATCHTOWER = "watchtower";
    public static final String SHRINE = "shrine";

    private final List<CampStructure> structures;

    @Inject
    CampStructures(@NotNull CampConfig config, @NotNull StructureCatalogue catalogue) {
        final StructureFlags permanent = StructureFlags.builder().demolishable(false).build();
        final StructureFlags ordinary = StructureFlags.builder().build();
        final Set<String> afterHall = Set.of(CampConstruction.GREAT_HALL);

        this.structures = List.of(
                new CampStructure(CampConstruction.GREAT_HALL, 1, Set.of(), null, permanent, false, config),
                new CampStructure(BARRACKS, 1, afterHall, null, permanent, false, config),
                new CampStructure(DOCK, 1, afterHall, null,
                        StructureFlags.builder().demolishable(false).movable(false).startsBroken(true).build(), false, config),
                new CampStructure(WORKSHOP, 1, afterHall, null, ordinary, false, config),
                new CampStructure(STOREHOUSE, 1, afterHall, null, ordinary, false, config),
                new CampStructure(CARPENTER, 1, afterHall, null, ordinary, true, config),
                new CampStructure(TRAINING_GROUNDS, 1, afterHall, null, ordinary, true, config),
                new CampStructure(FISHERY, 1, afterHall, null, ordinary, true, config),
                new CampStructure(GRANARY, 1, afterHall, null, ordinary, true, config),
                new CampStructure(MILL, 1, afterHall, null, ordinary, true, config),
                new CampStructure(TANNERY, 2, afterHall, null, ordinary, true, config),
                new CampStructure(TRADE_POST, 2, afterHall, null, ordinary, true, config),
                new CampStructure(FORGE, 2, afterHall, null, ordinary, true, config),
                new CampStructure(TREASURY, 2, afterHall, null, ordinary, true, config),
                new CampStructure(ARMORY, 2, afterHall, null, ordinary, true, config),
                new CampStructure(BANNER_STAND, 2, afterHall, null, ordinary, true, config),
                new CampStructure(WAYSTONE, 2, afterHall, null, ordinary, true, config),
                new CampStructure(WAR_TABLE, 3, afterHall, null, ordinary, true, config),
                new CampStructure(AUCTION_HOUSE, 3, afterHall, null, ordinary, true, config),
                new CampStructure(WATCHTOWER, 3, afterHall, null, ordinary, true, config),
                new CampStructure(SHRINE, 3, afterHall, null, ordinary, true, config));
        structures.forEach(catalogue::register);
    }

    public @NotNull Collection<CampStructure> all() {
        return structures;
    }

    public @NotNull Optional<CampStructure> find(@NotNull String id) {
        return structures.stream().filter(structure -> structure.getId().equals(id)).findFirst();
    }
}
