package me.mykindos.betterpvp.clans.world.camp.structure;

import me.mykindos.betterpvp.clans.world.camp.CampConfig;
import me.mykindos.betterpvp.clans.world.camp.CampConstruction;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureStage;
import me.mykindos.betterpvp.core.world.construction.StructureType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CampStructuresTest {

    private final CampConfig config = mock(CampConfig.class);
    private final StructureCatalogue catalogue = new StructureCatalogue();

    @Test
    void everyStructureIsRegisteredUnderItsGreatHallStage() {
        when(config.structure(anyString())).thenReturn(Optional.empty());
        new CampStructures(config, catalogue);

        assertEquals(Map.of(
                1, Set.of("great_hall", "barracks", "dock", "workshop", "storehouse", "carpenter", "training_grounds",
                        "fishery", "granary", "mill"),
                2, Set.of("tannery", "trade_post", "forge", "treasury", "armory", "banner_stand", "waystone"),
                3, Set.of("war_table", "auction_house", "watchtower", "shrine")),
                catalogue.all().stream().collect(Collectors.groupingBy(StructureType::getTier,
                        Collectors.mapping(StructureType::getId, Collectors.toSet()))));
    }

    @Test
    void aStandInIsPlacedMovedAndDemolishedLikeAnyOtherAndSaysItDoesNothing() {
        when(config.structure(anyString())).thenReturn(Optional.empty());
        new CampStructures(config, catalogue);

        final CampStructure forge = (CampStructure) find(CampStructures.FORGE);
        assertTrue(forge.getFlags().isMovable());
        assertTrue(forge.getFlags().isDemolishable());
        assertFalse(forge.getFlags().isStartsBroken());
        assertEquals("clans.camp.structure.forge.name", key(forge.getDisplayName()));
        assertEquals("clans.camp.structure.stand_in.description", key(forge.getDescription()));
        assertEquals("clans.camp.structure.stand_in.stage", key(forge.stageName(0)));
        assertEquals("clans.camp.structure.workshop.stage.1",
                key(((CampStructure) find(CampStructures.WORKSHOP)).stageName(0)));
    }

    @Test
    void theHallBarracksAndDockCannotBeDemolishedAndTheDockNeverMoves() {
        when(config.structure(anyString())).thenReturn(Optional.empty());
        new CampStructures(config, catalogue);

        assertFalse(find(CampConstruction.GREAT_HALL).getFlags().isDemolishable());
        assertFalse(find(CampStructures.BARRACKS).getFlags().isDemolishable());
        assertFalse(find(CampStructures.DOCK).getFlags().isDemolishable());
        assertFalse(find(CampStructures.DOCK).getFlags().isMovable());
        assertTrue(find(CampStructures.DOCK).getFlags().isStartsBroken());
        assertTrue(find(CampStructures.STOREHOUSE).getFlags().isDemolishable());
    }

    @Test
    void everythingButTheHallNeedsTheHallFirst() {
        when(config.structure(anyString())).thenReturn(Optional.empty());
        new CampStructures(config, catalogue);

        assertTrue(find(CampConstruction.GREAT_HALL).getRequiredStructures().isEmpty());
        assertEquals(Set.of(CampConstruction.GREAT_HALL), find(CampStructures.WORKSHOP).getRequiredStructures());
    }

    @Test
    void numbersComeFromTheConfig() {
        final CampConfig.StructureNumbers numbers = new CampConfig.StructureNumbers(
                List.of(new StructureStage("camps/storehouse_1", ResourceCost.of(Map.of("wood", 120)),
                        Duration.ofMinutes(15))),
                ResourceCost.NONE, Duration.ZERO, ResourceCost.of(Map.of("wood", 40)), Duration.ofMinutes(3),
                0.25, Material.CHEST);
        when(config.structure(anyString())).thenReturn(Optional.empty());
        when(config.structure(CampStructures.STOREHOUSE)).thenReturn(Optional.of(numbers));
        new CampStructures(config, catalogue);

        final StructureType storehouse = find(CampStructures.STOREHOUSE);
        assertEquals(120, storehouse.stage(0).getCost().get("wood"));
        assertEquals(Duration.ofMinutes(3), storehouse.getRepairTime());
        assertEquals(0.25, storehouse.getFlags().getDemolishRefund(), 1e-9);
        assertTrue(storehouse.getFlags().isDemolishable(), "config never changes what the code says it allows");
    }

    private static String key(Component component) {
        return ((TranslatableComponent) component).key();
    }

    private StructureType find(String id) {
        return catalogue.find(id).orElseThrow();
    }
}
