package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.CampWageFund;
import me.mykindos.betterpvp.clans.world.camp.upgrade.WagePolicy;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.settler.SettlerState;
import me.mykindos.betterpvp.core.world.settler.wage.Payroll;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Optional;

import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The wage fund: what it holds and how long that lasts, who may pay into it, and the wage policy's chip-in switch.
 */
class WageFundMenuTest {

    private static final SiteKey CAMP = Camps.keyFor(7);

    private PluginHarness<Clans, ClansComponent> harness;
    private final HallMenus menus = mock(HallMenus.class);
    private final CampWageFund fund = mock(CampWageFund.class);
    private final Payroll payroll = mock(Payroll.class);
    private final WagePolicy policy = mock(WagePolicy.class);
    private final Roster roster = mock(Roster.class);
    private PlayerMock viewer;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Payer");
        final SettlerService settlers = mock(SettlerService.class);
        when(menus.getWageFund()).thenReturn(fund);
        when(menus.getPayroll()).thenReturn(payroll);
        when(menus.getWagePolicy()).thenReturn(policy);
        when(menus.getSettlers()).thenReturn(settlers);
        when(settlers.roster(CAMP)).thenReturn(Optional.of(roster));
        when(roster.inState(any())).thenReturn(List.of());
        when(menus.mayPay(viewer, CAMP)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theFundShowsItsBalanceTheHourlyCostHowLongItLastsAndStrikers() {
        when(fund.balance(CAMP)).thenReturn(1_200L);
        when(payroll.hourly(CAMP)).thenReturn(600.0);
        when(roster.inState(SettlerState.STRIKING)).thenReturn(List.of(mock(Settler.class)));

        final WageFundMenu menu = new WageFundMenu(menus, viewer, CAMP, null);

        verify(payroll).settle(CAMP);
        final ItemView summary = view(menu, 4).orElseThrow();
        assertTrue(mentions(summary.getDisplayName(), "clans.camp.hall.wages.fund"));
        assertTrue(loreMentions(summary, "clans.camp.hall.wages.covers"));
        assertTrue(loreMentions(summary, "clans.camp.hall.wages.striking"));
    }

    @Test
    void anIdleCampSaysNothingAboutHowLongTheFundLasts() {
        when(payroll.hourly(CAMP)).thenReturn(0.0);

        final WageFundMenu menu = new WageFundMenu(menus, viewer, CAMP, null);

        assertFalse(loreMentions(view(menu, 4).orElseThrow(), "clans.camp.hall.wages.covers"));
        assertFalse(loreMentions(view(menu, 4).orElseThrow(), "clans.camp.hall.wages.striking"));
    }

    @Test
    void aMemberWhoMayPayPaysTheAmountTheyPick() {
        final WageFundMenu menu = new WageFundMenu(menus, viewer, CAMP, null);

        click(menu, 11, viewer, ClickType.LEFT);
        click(menu, 15, viewer, ClickType.LEFT);

        verify(menus).pay(viewer, CAMP, 1_000);
        verify(menus).pay(viewer, CAMP, 100_000);
    }

    @Test
    void aMemberWhoMayNotPayIsToldWhyAndPaysNothing() {
        when(menus.mayPay(viewer, CAMP)).thenReturn(false);
        final WageFundMenu menu = new WageFundMenu(menus, viewer, CAMP, null);

        assertTrue(loreMentions(view(menu, 13).orElseThrow(), "clans.settler.card.not_allowed"));
        click(menu, 13, viewer, ClickType.LEFT);

        verify(menus, never()).pay(any(), any(), anyLong());
    }

    @Test
    void theWagePolicyAddsAChipInSwitchThatToggles() {
        assertTrue(view(new WageFundMenu(menus, viewer, CAMP, null), 26).isEmpty(), "Only with the wage policy");

        when(policy.isActive(CAMP)).thenReturn(true);
        when(policy.contributes(CAMP, viewer.getUniqueId())).thenReturn(true);
        final WageFundMenu menu = new WageFundMenu(menus, viewer, CAMP, null);

        assertEquals(Material.LIME_DYE, view(menu, 26).orElseThrow().getMaterial());
        click(menu, 26, viewer, ClickType.LEFT);
        verify(policy).toggle(viewer, CAMP);
    }

}
