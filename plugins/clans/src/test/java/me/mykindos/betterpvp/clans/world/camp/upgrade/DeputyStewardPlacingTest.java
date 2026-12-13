package me.mykindos.betterpvp.clans.world.camp.upgrade;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampConstruction;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.construction.ConstructionSite;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.construction.Worksite;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Placing and dismissing the Deputy Steward: who may, where it may stand, and what the camp record keeps.
 */
class DeputyStewardPlacingTest {

    private static final SiteKey CAMP = Camps.keyFor(7);

    private PluginHarness<Clans, ClansComponent> harness;
    private final CampUpgrades upgrades = mock(CampUpgrades.class);
    private final CampStore store = mock(CampStore.class);
    private final CampPermissions permissions = mock(CampPermissions.class);
    private final ConstructionSites sites = mock(ConstructionSites.class);
    private final Camp camp = new Camp();
    private DeputySteward deputy;
    private PlayerMock leader;
    private World world;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        leader = harness.join("Leader");
        world = leader.getWorld();
        deputy = MenuProbe.build(DeputySteward.class, upgrades, store, permissions, sites);
        when(store.cached(7)).thenReturn(Optional.of(camp));
        when(upgrades.has(CAMP, CampConstruction.GREAT_HALL, DeputySteward.ID)).thenReturn(true);
        when(permissions.allows(leader, 7, ConstructionAction.MOVE)).thenReturn(true);
        when(sites.worksite(world)).thenReturn(Optional.of(
                new Worksite(CAMP, mock(ConstructionSite.class), new Holding(), world)));
        standOnStone(10, 64, 10);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theDeputyIsPlacedWhereTheLeaderStands() {
        assertFalse(deputy.isPlaced(CAMP));

        assertNull(deputy.place(leader, CAMP));

        assertNotNull(camp.getDeputy());
        assertTrue(deputy.isPlaced(CAMP));
        verify(store).changed(7);
    }

    @Test
    void itNeedsGroundAndTheCampItBelongsTo() {
        leader.teleport(new Location(world, 30.5, 120, 30.5));
        assertEquals("clans.camp.upgrade.deputy_steward.no_ground", deputy.place(leader, CAMP));

        standOnStone(10, 64, 10);
        when(sites.worksite(world)).thenReturn(Optional.of(
                new Worksite(Camps.keyFor(8), mock(ConstructionSite.class), new Holding(), world)));
        assertEquals("clans.camp.upgrade.deputy_steward.not_here", deputy.place(leader, CAMP));

        assertNull(camp.getDeputy());
        verify(store, never()).changed(anyLong());
    }

    @Test
    void placingIsRefusedWithoutTheUpgradeTheRankOrALoadedCamp() {
        when(permissions.allows(leader, 7, ConstructionAction.MOVE)).thenReturn(false);
        assertEquals("clans.settler.card.not_allowed", deputy.place(leader, CAMP));

        when(upgrades.has(CAMP, CampConstruction.GREAT_HALL, DeputySteward.ID)).thenReturn(false);
        assertFalse(deputy.isActive(CAMP));
        assertEquals("clans.camp.upgrade.deputy_steward.inactive", deputy.place(leader, CAMP));

        when(store.cached(7)).thenReturn(Optional.empty());
        assertEquals("core.settler.not_loaded", deputy.place(leader, CAMP));
        assertNull(camp.getDeputy());
    }

    @Test
    void aPlacedDeputyIsDismissedAndAnAbsentOneSaysSo() {
        assertEquals("clans.camp.upgrade.deputy_steward.not_placed", deputy.dismiss(leader, CAMP));

        deputy.place(leader, CAMP);
        assertNull(deputy.dismiss(leader, CAMP));

        assertNull(camp.getDeputy());
        assertFalse(deputy.isPlaced(CAMP));
    }

    private void standOnStone(int x, int y, int z) {
        world.getBlockAt(x, y - 1, z).setType(Material.STONE);
        world.getBlockAt(x, y, z).setType(Material.AIR);
        world.getBlockAt(x, y + 1, z).setType(Material.AIR);
        leader.teleport(new Location(world, x + 0.5, y, z + 0.5));
    }

}
