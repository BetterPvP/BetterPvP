package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceKind;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureStage;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The camp numbers read from {@code camps.yml}: the shipped file reads as intended, and a mistake in it falls back
 * rather than breaking camps.
 */
class CampConfigTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private CampConfig config;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        config = new CampConfig(harness.getPlugin());
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void resourcesAreDepositedByItemAndOverflowAsTheirOwnItem() {
        assertEquals(2500, config.getChestCapacity());
        assertEquals(new CampConfig.Deposit(ResourceKind.WOOD, 1), config.depositValue("MINECRAFT:OAK_LOG").orElseThrow());
        assertEquals(ResourceKind.IRON, config.depositValue("minecraft:raw_iron").orElseThrow().getKind());
        assertTrue(config.depositValue("minecraft:diamond").isEmpty());
        assertEquals(Material.OAK_LOG, config.overflowItem(ResourceKind.WOOD));
        assertEquals(Material.COBBLESTONE, config.overflowItem(ResourceKind.STONE));
    }

    @Test
    void aStructureHasItsStagesUpkeepAndIcon() {
        final CampConfig.StructureNumbers hall = config.structure("great_hall").orElseThrow();

        assertEquals(3, hall.getStages().size());
        final StructureStage second = hall.getStages().get(1);
        assertEquals("camps/great_hall_2", second.getSchematic());
        assertEquals(400, second.getCost().get("wood"));
        assertEquals(Duration.ofHours(1), second.getBuildTime());
        assertEquals(2, second.getWorkers());
        assertTrue(hall.getStages().getFirst().getCost().isFree());
        assertEquals(Material.BELL, hall.getIcon());
        assertEquals(50, hall.getRepairCost().get("stone"));
        assertEquals(Duration.ofMinutes(5), hall.getRepairTime());
        assertTrue(hall.getMoveCost().isFree());

        assertTrue(config.structure("castle").isEmpty());
    }

    @Test
    void ranksStartWithTheShippedPermissions() {
        final Map<ClanMember.MemberRank, Set<ConstructionAction>> permissions = config.defaultPermissions();

        assertEquals(EnumSet.of(ConstructionAction.BUILD, ConstructionAction.CLAIM, ConstructionAction.REPAIR),
                permissions.get(ClanMember.MemberRank.MEMBER));
        assertEquals(EnumSet.of(ConstructionAction.CLAIM), permissions.get(ClanMember.MemberRank.RECRUIT));
        assertTrue(config.defaultAllyActions().isEmpty());
        assertFalse(config.isAllyContainers());
        assertTrue(config.defaultSettlerPermissions().get(ClanMember.MemberRank.LEADER).contains(SettlerAction.HIRE));
    }

    @Test
    void everyStageNeedsTheSpecsMinimumOfWorkers() {
        for (String structure : List.of("great_hall", "barracks", "workshop", "storehouse")) {
            assertEquals(List.of(1, 2, 3), config.structure(structure).orElseThrow().getStages().stream()
                    .map(StructureStage::getWorkers).toList(), structure);
        }
    }

    @Test
    void theStandInsCostWhatTheirFirstLevelWill() {
        assertEquals(Map.of("wood", 1000, "stone", 500, "iron", 100), standIn("carpenter").getCost().getAmounts());
        assertEquals(Map.of("wood", 800, "stone", 2800, "iron", 700), standIn("forge").getCost().getAmounts());
        assertEquals(Map.of("wood", 3000, "stone", 1000, "iron", 800), standIn("watchtower").getCost().getAmounts());
        for (String structure : List.of("carpenter", "training_grounds", "fishery", "granary", "mill", "tannery",
                "trade_post", "forge", "treasury", "armory", "banner_stand", "waystone", "war_table", "auction_house",
                "watchtower", "shrine")) {
            assertEquals("camps/" + structure + "_1", standIn(structure).getSchematic());
            assertEquals(3, standIn(structure).getCost().getAmounts().size(), structure);
        }
    }

    private StructureStage standIn(String structure) {
        return config.structure(structure).orElseThrow().getStages().getFirst();
    }

    @Test
    void theStartingWorkerIsEnoughToRepairTheDock() {
        assertEquals(1, config.structure("dock").orElseThrow().getStages().getFirst().getWorkers());
    }

    @Test
    void aMistakeInTheFileFallsBackInsteadOfBreakingCamps() {
        final ExtendedYamlConfiguration yaml = harness.getPlugin().getConfig("camps");
        yaml.set("permissions.MEMBER", List.of("build", "fly"));
        yaml.set("permissions.settlers.MEMBER", List.of("assign", "juggle"));
        yaml.set("structures.shed.icon", "NOT_A_BLOCK");
        yaml.set("resources.overflow-item.iron", "minecraft:not_an_item");

        config.reload();

        assertEquals(EnumSet.of(ConstructionAction.BUILD), config.defaultPermissions().get(ClanMember.MemberRank.MEMBER),
                "Unknown actions are left out, and names are read in any case");
        assertEquals(EnumSet.of(SettlerAction.ASSIGN),
                config.defaultSettlerPermissions().get(ClanMember.MemberRank.MEMBER));
        final CampConfig.StructureNumbers shed = config.structure("shed").orElseThrow();
        assertEquals(List.of(new StructureStage("shed", ResourceCost.NONE,
                Duration.ZERO)), shed.getStages(), "A structure without stages is one free stage named after it");
        assertEquals(Material.BRICKS, shed.getIcon());
        assertNull(config.overflowItem(ResourceKind.IRON));
    }

}
