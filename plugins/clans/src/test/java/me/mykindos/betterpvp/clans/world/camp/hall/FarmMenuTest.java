package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.protection.CampGrounds;
import me.mykindos.betterpvp.clans.world.camp.settler.FarmWorkplace;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.SettlerCards;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import me.mykindos.betterpvp.core.world.settler.SettlerResult;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The camp's farm: what it gives, the Farmers on it, and sending an idle Farmer there.
 */
class FarmMenuTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final int SUMMARY = 4;
    private static final int FIRST_WORKING = 10;
    private static final int FIRST_IDLE = 28;
    private static final int NONE_FREE = 31;

    private PluginHarness<Clans, ClansComponent> harness;
    private final HallMenus menus = mock(HallMenus.class);
    private final FarmWorkplace farm = mock(FarmWorkplace.class);
    private final SettlerService settlers = mock(SettlerService.class);
    private final SettlerCards cards = mock(SettlerCards.class);
    private final CampPermissions permissions = mock(CampPermissions.class);
    private PlayerMock viewer;
    private final Settler working = farmer("Ada");
    private final Settler idle = farmer("Bo");

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Leader");
        when(menus.getFarm()).thenReturn(farm);
        when(menus.getSettlers()).thenReturn(settlers);
        when(menus.getCards()).thenReturn(cards);
        when(menus.getPermissions()).thenReturn(permissions);
        when(farm.farmers(CAMP)).thenReturn(List.of(working));
        when(farm.idleFarmers(CAMP)).thenReturn(List.of(idle));
        when(farm.slots(CAMP)).thenReturn(3);
        when(farm.growth(CAMP)).thenReturn(0.25);
        when(permissions.allows(viewer, 7, SettlerAction.ASSIGN)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theFarmShowsWhatItGivesAndHowManyWorkIt() {
        final FarmMenu menu = open();

        assertTrue(loreMentions(view(menu, SUMMARY).orElseThrow(), "clans.camp.hall.farm.growth"));
        assertTrue(loreMentions(view(menu, SUMMARY).orElseThrow(), "clans.camp.hall.farm.slots"));
        click(menu, FIRST_WORKING, viewer, ClickType.LEFT);
        verify(cards).open(eq(viewer), eq(CAMP), eq(working.getId()), any());
    }

    @Test
    void aFarmWithoutALimitLeavesTheSlotsOutAndOneWithoutIdleFarmersSaysSo() {
        when(farm.slots(CAMP)).thenReturn(-1);
        when(farm.idleFarmers(CAMP)).thenReturn(List.of());

        final FarmMenu menu = open();

        assertFalse(loreMentions(view(menu, SUMMARY).orElseThrow(), "clans.camp.hall.farm.slots"));
        assertEquals(Material.BARRIER, view(menu, NONE_FREE).orElseThrow().getMaterial());
    }

    @Test
    void anIdleFarmerIsSentToTheFarmOrTheRefusalIsShown() {
        when(settlers.assign(viewer, CAMP, idle.getId(), CampGrounds.FARM)).thenReturn(SettlerResult.done(idle));
        click(open(), FIRST_IDLE, viewer, ClickType.LEFT);
        verify(settlers).assign(viewer, CAMP, idle.getId(), CampGrounds.FARM);
        verify(cards, never()).tell(any(), any());

        when(settlers.assign(viewer, CAMP, idle.getId(), CampGrounds.FARM))
                .thenReturn(SettlerResult.refused("core.settler.farm_full"));
        click(open(), FIRST_IDLE, viewer, ClickType.LEFT);
        verify(cards).tell(eq(viewer), any());
    }

    @Test
    void someoneWhoMayNotAssignIsToldWhyAndSendsNobody() {
        when(permissions.allows(viewer, 7, SettlerAction.ASSIGN)).thenReturn(false);
        final FarmMenu menu = open();

        assertTrue(loreMentions(view(menu, FIRST_IDLE).orElseThrow(), "clans.settler.card.not_allowed"));
        click(menu, FIRST_IDLE, viewer, ClickType.LEFT);

        verify(settlers, never()).assign(any(), any(), any(), anyString());
    }

    private FarmMenu open() {
        return new FarmMenu(menus, viewer, CAMP, null);
    }

    private static Settler farmer(String name) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName(name);
        return settler;
    }

}
