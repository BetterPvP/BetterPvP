package me.mykindos.betterpvp.clans.world.camp.menu;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.CampConfig;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.resource.CampResources;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import me.mykindos.betterpvp.clans.world.camp.upgrade.BuildQueue;
import me.mykindos.betterpvp.clans.world.camp.upgrade.RushOrder;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.construction.ConstructionResult;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.ConstructionSite;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.construction.Worksite;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.named;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.slotNamed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * What a camp offers to do to one of its structures, from the shipped camp numbers: which actions each state allows,
 * why one is refused, and that cancelling and demolishing take a second click.
 */
class StructureActionsMenuTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final long NOW = 1_000_000L;

    private PluginHarness<Clans, ClansComponent> harness;
    private CampStructures structures;
    private final StructureMenus menus = mock(StructureMenus.class);
    private final ConstructionService construction = mock(ConstructionService.class);
    private final CampPermissions permissions = mock(CampPermissions.class);
    private final CampResources resources = mock(CampResources.class);
    private final Holding holding = new Holding();
    private PlayerMock viewer;
    private Worksite worksite;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        final CampConfig config = MenuProbe.build(CampConfig.class, harness.getPlugin());
        structures = MenuProbe.build(CampStructures.class, config, new StructureCatalogue(), mock(CampUpgrades.class));
        viewer = harness.join("Builder");
        worksite = new Worksite(CAMP, mock(ConstructionSite.class), holding, viewer.getWorld());

        final StructureStatusTracker tracker = mock(StructureStatusTracker.class);
        when(tracker.now()).thenReturn(NOW);
        final ConstructionSites sites = mock(ConstructionSites.class);
        when(sites.demolishRefund(any(), any(), any())).thenReturn(ResourceCost.of(Map.of("wood", 10)));
        when(menus.getTracker()).thenReturn(tracker);
        when(menus.getSites()).thenReturn(sites);
        when(menus.getConstruction()).thenReturn(construction);
        when(menus.getPermissions()).thenReturn(permissions);
        when(menus.getResources()).thenReturn(resources);
        when(menus.getBuildQueue()).thenReturn(mock(BuildQueue.class));
        when(menus.getRushOrder()).thenReturn(mock(RushOrder.class));
        when(menus.holding(CAMP)).thenReturn(Optional.of(holding));
        when(menus.type(anyString())).thenAnswer(invocation -> structures.find(invocation.getArgument(0)));
        when(menus.worksite(viewer, CAMP)).thenReturn(Optional.of(worksite));
        when(permissions.allows(any(), anyLong(), any(ConstructionAction.class))).thenReturn(true);
        when(resources.canAfford(any(), any())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void anActiveWorkshopCanBeAdvancedMovedOrDemolished() {
        final StructureActionsMenu menu = open(placed(CampStructures.WORKSHOP, StructureCondition.ACTIVE));

        assertTrue(slotNamed(menu, "clans.camp.menu.structures.action.advance").isPresent());
        assertTrue(slotNamed(menu, "clans.camp.menu.structures.action.move").isPresent());
        assertTrue(slotNamed(menu, "clans.camp.menu.structures.action.demolish").isPresent());
        assertFalse(slotNamed(menu, "clans.camp.menu.structures.action.repair").isPresent());
        assertFalse(slotNamed(menu, "clans.camp.menu.structures.action.cancel").isPresent());
        assertFalse(slotNamed(menu, "clans.camp.menu.structures.action.claim").isPresent());
    }

    @Test
    void aBrokenDockCanOnlyBeRepairedAndRepairingRunsAtOnce() {
        final PlacedStructure dock = placed(CampStructures.DOCK, StructureCondition.NEEDS_REPAIR);
        when(construction.repair(viewer, viewer.getWorld(), dock.getId())).thenReturn(ConstructionResult.done(dock));
        final StructureActionsMenu menu = open(dock);

        assertFalse(slotNamed(menu, "clans.camp.menu.structures.action.move").isPresent(), "The dock stays put");
        assertFalse(slotNamed(menu, "clans.camp.menu.structures.action.demolish").isPresent());

        click(menu, "clans.camp.menu.structures.action.repair", viewer);
        verify(construction).repair(viewer, viewer.getWorld(), dock.getId());
    }

    @Test
    void demolishingTakesASecondClick() {
        final PlacedStructure workshop = placed(CampStructures.WORKSHOP, StructureCondition.ACTIVE);
        when(construction.demolish(viewer, viewer.getWorld(), workshop.getId()))
                .thenReturn(ConstructionResult.refused("core.construction.busy"));

        click(open(workshop), "clans.camp.menu.structures.action.demolish", viewer);
        verify(construction, never()).demolish(any(), any(), any());

        final StructureActionsMenu armed = new StructureActionsMenu(menus, viewer, CAMP, workshop.getId(), null,
                ConstructionAction.DEMOLISH);
        assertTrue(named(armed, "clans.camp.menu.structures.action.demolish").isGlow(), "Armed for the second click");
        click(armed, "clans.camp.menu.structures.action.demolish", viewer);
        verify(construction).demolish(viewer, viewer.getWorld(), workshop.getId());
    }

    @Test
    void aRunningJobCanBeCancelledAndAFinishedOneClaimed() {
        final PlacedStructure building = placed(CampStructures.WORKSHOP, StructureCondition.UNDER_CONSTRUCTION);
        building.setJob(Job.start(JobKind.BUILD, Duration.ofMinutes(10), ResourceCost.NONE, 0, NOW));
        assertTrue(slotNamed(open(building), "clans.camp.menu.structures.action.cancel").isPresent());

        building.setJob(Job.start(JobKind.BUILD, Duration.ZERO, ResourceCost.NONE, 0, NOW - 1));
        when(construction.claim(viewer, viewer.getWorld(), building.getId())).thenReturn(ConstructionResult.done(building));
        final StructureActionsMenu ready = open(building);
        click(ready, "clans.camp.menu.structures.action.claim", viewer);
        verify(construction).claim(viewer, viewer.getWorld(), building.getId());
    }

    @Test
    void movingHandsOverAPlanForTheStructure() {
        final PlacedStructure workshop = placed(CampStructures.WORKSHOP, StructureCondition.ACTIVE);
        final BlueprintSessions blueprints = mock(BlueprintSessions.class);
        when(blueprints.blueprintToMove(any(), any())).thenReturn(new ItemStack(Material.PAPER));
        when(menus.getBlueprints()).thenReturn(blueprints);

        click(open(workshop), "clans.camp.menu.structures.action.move", viewer);

        assertTrue(viewer.getInventory().contains(Material.PAPER));
    }

    @Test
    void anActionSaysWhyItIsRefused() {
        final PlacedStructure workshop = placed(CampStructures.WORKSHOP, StructureCondition.ACTIVE);
        when(resources.canAfford(any(), any())).thenReturn(false);
        assertTrue(loreMentions(named(open(workshop), "clans.camp.menu.structures.action.advance"),
                "core.construction.cannot_afford"));

        when(permissions.allows(any(), anyLong(), any(ConstructionAction.class))).thenReturn(false);
        assertTrue(loreMentions(named(open(workshop), "clans.camp.menu.structures.action.demolish"),
                "clans.settler.card.not_allowed"));

        when(menus.worksite(viewer, CAMP)).thenReturn(Optional.empty());
        final StructureActionsMenu away = open(workshop);
        assertTrue(loreMentions(named(away, "clans.camp.menu.structures.action.demolish"),
                "clans.camp.menu.structures.not_in_camp"));
        click(away, "clans.camp.menu.structures.action.demolish", viewer);
        verify(construction, never()).demolish(any(), any(), any());
    }

    @Test
    void aStructureThatIsGoneShowsOnlyThatItIsMissing() {
        final StructureActionsMenu menu = new StructureActionsMenu(menus, viewer, CAMP, UUID.randomUUID(), null, null);

        assertEquals(Material.BARRIER, MenuProbe.view(menu, 13).orElseThrow().getMaterial());
        assertFalse(slotNamed(menu, "clans.camp.menu.structures.action.move").isPresent());
    }

    private StructureActionsMenu open(PlacedStructure structure) {
        return new StructureActionsMenu(menus, viewer, CAMP, structure.getId(), null, null);
    }

    private PlacedStructure placed(String type, StructureCondition condition) {
        holding.getStructures().clear();
        final PlacedStructure structure = new PlacedStructure(UUID.randomUUID(), type, new StructurePosition(0, 64, 0, 0),
                condition);
        holding.getStructures().add(structure);
        return structure;
    }

}
