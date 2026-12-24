package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructure;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import me.mykindos.betterpvp.clans.world.camp.structure.UpgradePage;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionChecks;
import me.mykindos.betterpvp.core.world.construction.ConstructionResult;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureStage;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.construction.StructureUpgrade;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A structure's upgrades, one row per stage: which stages are open, locked or chosen, and what clicking an upgrade
 * does in each state.
 */
class StructureUpgradesMenuTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final long NOW = 1_000_000L;
    /** Row 0 is stage 0, its first upgrade in column 2. Row 1 is stage 1. */
    private static final int STAGE_ZERO = 0;
    private static final int STAGE_TWO = 18;
    private static final int CRATE = 2;
    private static final int RACK = 3;
    private static final int DRUM = 9 + 2;

    private PluginHarness<Clans, ClansComponent> harness;
    private final HallMenus menus = mock(HallMenus.class);
    private final ConstructionChecks checks = mock(ConstructionChecks.class);
    private final ConstructionService construction = mock(ConstructionService.class);
    private final CampUpgrades upgrades = mock(CampUpgrades.class);
    private final CampStructure type = mock(CampStructure.class);
    private PlayerMock viewer;
    private PlacedStructure barracks;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Leader");
        final StructureStage stage = new StructureStage("camps/barracks", ResourceCost.NONE, Duration.ZERO);
        when(type.getStages()).thenReturn(List.of(stage, stage, stage));
        when(type.stage(any(Integer.class))).thenReturn(stage);
        when(type.getUpgrades()).thenReturn(List.of(upgrade("supply_crate", 0), upgrade("weapon_rack", 0),
                upgrade("war_drum", 1)));
        when(type.upgrade(anyString())).thenCallRealMethod();
        when(type.pickedAt(any(), any(Integer.class))).thenCallRealMethod();
        when(type.stageName(any(Integer.class))).thenReturn(Component.text("Barracks"));
        when(type.getIcon()).thenReturn(Material.RED_BED);
        when(type.upgradeIcon(anyString())).thenReturn(Material.BARREL);
        when(type.getDisplayName()).thenReturn(Component.text("Barracks"));
        final StructureStatusTracker tracker = mock(StructureStatusTracker.class);
        when(tracker.now()).thenReturn(NOW);
        when(menus.getTracker()).thenReturn(tracker);
        when(menus.getChecks()).thenReturn(checks);
        when(menus.getConstruction()).thenReturn(construction);
        when(menus.getUpgrades()).thenReturn(upgrades);
        when(upgrades.page(anyString())).thenReturn(Optional.empty());
        when(checks.upgradeUnavailable(any(), any(), any(), anyString())).thenReturn(Optional.empty());
        barracks = new PlacedStructure(UUID.randomUUID(), "barracks", new StructurePosition(0, 64, 0, 0),
                StructureCondition.ACTIVE);
        barracks.setStage(1);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void eachStageSaysWhetherItsUpgradeIsOpenChosenOrLocked() {
        barracks.getUpgrades().put(1, "war_drum");

        final StructureUpgradesMenu menu = open();

        assertTrue(loreMentions(view(menu, STAGE_ZERO).orElseThrow(), "clans.camp.upgrade.menu.stage_open"));
        assertTrue(loreMentions(view(menu, 9).orElseThrow(), "clans.camp.upgrade.menu.stage_chosen"));
        assertTrue(loreMentions(view(menu, STAGE_TWO).orElseThrow(), "clans.camp.upgrade.menu.stage_locked"));
        assertEquals(Material.GRAY_DYE, view(menu, STAGE_TWO).orElseThrow().getMaterial());
    }

    @Test
    void anOpenUpgradeIsFittedWhenClicked() {
        when(construction.upgrade(viewer, viewer.getWorld(), barracks.getId(), "supply_crate"))
                .thenReturn(ConstructionResult.done(barracks));

        click(open(), CRATE, viewer, ClickType.LEFT);

        verify(construction).upgrade(viewer, viewer.getWorld(), barracks.getId(), "supply_crate");
        verify(menus).confirm(eq(viewer), eq("clans.camp.upgrade.menu.started"), any());
    }

    @Test
    void aRefusedFittingSaysWhyAndAnUnavailableUpgradeCannotBeClicked() {
        when(construction.upgrade(viewer, viewer.getWorld(), barracks.getId(), "supply_crate"))
                .thenReturn(ConstructionResult.refused("core.construction.cannot_afford"));
        click(open(), CRATE, viewer, ClickType.LEFT);
        verify(menus).tell(eq(viewer), any());
        verify(menus, never()).confirm(any(), anyString(), any());

        when(checks.upgradeUnavailable(any(), any(), any(), eq("weapon_rack")))
                .thenReturn(Optional.of(ConstructionResult.reason("core.construction.upgrade_taken")));
        final StructureUpgradesMenu menu = open();
        assertEquals(Material.RED_CONCRETE, view(menu, RACK).orElseThrow().getMaterial());
        click(menu, RACK, viewer, ClickType.LEFT);
        verify(construction, never()).upgrade(any(), any(), any(), eq("weapon_rack"));
    }

    @Test
    void aChosenUpgradeOpensItsPageAndOneBeingFittedShowsTheTimeLeft() {
        barracks.getUpgrades().put(1, "war_drum");
        final UpgradePage page = mock(UpgradePage.class);
        when(upgrades.page("war_drum")).thenReturn(Optional.of(page));
        final StructureUpgradesMenu chosen = open();
        assertTrue(view(chosen, DRUM).orElseThrow().isGlow());
        click(chosen, DRUM, viewer, ClickType.LEFT);
        verify(page).open(eq(viewer), eq(CAMP), eq(barracks), any());

        barracks.getUpgrades().clear();
        final Job fitting = Job.start(JobKind.FIT_UPGRADE, Duration.ofMinutes(5), ResourceCost.NONE, 1, NOW);
        fitting.setUpgrade("supply_crate");
        barracks.setJob(fitting);
        final StructureUpgradesMenu busy = open();
        assertTrue(loreMentions(view(busy, CRATE).orElseThrow(), "clans.camp.upgrade.menu.fitting"));
        click(busy, CRATE, viewer, ClickType.LEFT);
        verify(construction, never()).upgrade(any(), any(), any(), eq("supply_crate"));
    }

    private StructureUpgradesMenu open() {
        return new StructureUpgradesMenu(menus, viewer, CAMP, barracks, type, null);
    }

    private static StructureUpgrade upgrade(String id, int stage) {
        return new StructureUpgrade(id, stage, ResourceCost.of(Map.of("wood", 60)), Duration.ofMinutes(5), null);
    }

}
