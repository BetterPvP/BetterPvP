package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.SettlerCards;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.CampRecruitment;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.RecruitConfig;
import me.mykindos.betterpvp.clans.world.camp.upgrade.GuestQuarters;
import me.mykindos.betterpvp.clans.world.camp.upgrade.Harbourmaster;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.recruit.SettlerCandidate;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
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
 * The hiring board: who is looking for work and at what price, a paid new set, the Guest Quarters' reservations and
 * the way to the Harbourmaster.
 */
class HiringBoardMenuTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    /** Two candidates sit in the middle of the second row. */
    private static final int FIRST = 12;
    private static final int REROLL = 26;
    private static final int HARBOURMASTER = 18;

    private PluginHarness<Clans, ClansComponent> harness;
    private final HallMenus menus = mock(HallMenus.class);
    private final CampRecruitment recruitment = mock(CampRecruitment.class);
    private final GuestQuarters quarters = mock(GuestQuarters.class);
    private final Harbourmaster harbourmaster = mock(Harbourmaster.class);
    private final SettlerCards cards = mock(SettlerCards.class);
    private PlayerMock viewer;
    private SettlerCandidate ada;
    private SettlerCandidate bo;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Leader");
        ada = candidate("Ada");
        bo = candidate("Bo");
        when(recruitment.board(CAMP)).thenReturn(List.of(ada, bo));
        when(recruitment.boardRefreshAt(CAMP)).thenReturn(System.currentTimeMillis() + 600_000);
        when(recruitment.price(any(), any())).thenReturn(250L);
        final RecruitConfig config = mock(RecruitConfig.class);
        when(config.getReroll()).thenReturn(500L);
        when(menus.getRecruitment()).thenReturn(recruitment);
        when(menus.getRecruitConfig()).thenReturn(config);
        when(menus.getGuestQuarters()).thenReturn(quarters);
        when(menus.getHarbourmaster()).thenReturn(harbourmaster);
        when(menus.getCards()).thenReturn(cards);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void eachCandidateShowsTheirPriceAndOpensTheirCard() {
        final HiringBoardMenu menu = open();

        assertTrue(loreMentions(view(menu, FIRST).orElseThrow(), "clans.settler.recruit.price"));
        click(menu, FIRST + 1, viewer, ClickType.LEFT);

        verify(cards).openCandidate(eq(viewer), eq(CAMP), eq(bo.getSettler().getId()), any());
    }

    @Test
    void aNewSetIsBoughtOrRefusedWithItsReason() {
        when(recruitment.reroll(viewer, CAMP)).thenReturn(CompletableFuture.completedFuture(null));
        click(open(), REROLL, viewer, ClickType.LEFT);
        verify(recruitment).reroll(viewer, CAMP);
        verify(menus, never()).refuse(any(), anyString(), any());

        when(recruitment.reroll(viewer, CAMP))
                .thenReturn(CompletableFuture.completedFuture("clans.camp.hall.hiring.cannot_afford"));
        click(open(), REROLL, viewer, ClickType.LEFT);
        verify(menus).refuse(eq(viewer), eq("clans.camp.hall.hiring.cannot_afford"), any());
    }

    @Test
    void withGuestQuartersARightClickReservesACandidate() {
        when(quarters.isActive(CAMP)).thenReturn(true);
        when(quarters.isReserved(CAMP, ada)).thenReturn(true);
        final HiringBoardMenu menu = open();

        assertTrue(view(menu, FIRST).orElseThrow().isGlow());
        assertTrue(loreMentions(view(menu, FIRST).orElseThrow(), "clans.camp.upgrade.guest_quarters.reserved"));
        assertFalse(view(menu, FIRST + 1).orElseThrow().isGlow());

        click(menu, FIRST + 1, viewer, ClickType.RIGHT);
        verify(quarters).toggle(viewer, CAMP, bo.getSettler().getId());
        verify(cards, never()).openCandidate(any(), any(), any(), any());

        when(quarters.toggle(viewer, CAMP, ada.getSettler().getId())).thenReturn("clans.camp.upgrade.guest_quarters.full");
        click(open(), FIRST, viewer, ClickType.RIGHT);
        verify(menus).refuse(viewer, "clans.camp.upgrade.guest_quarters.full");
    }

    @Test
    void theHarbourmasterIsReachedFromTheBoardOnlyOnceTheDockHasOne() {
        assertTrue(view(open(), HARBOURMASTER).isEmpty());

        when(harbourmaster.has(CAMP)).thenReturn(true);

        assertTrue(view(open(), HARBOURMASTER).isPresent());
    }

    private HiringBoardMenu open() {
        return new HiringBoardMenu(menus, viewer, CAMP, null);
    }

    private static SettlerCandidate candidate(String name) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName(name);
        return new SettlerCandidate(settler, 250, Long.MAX_VALUE);
    }

}
