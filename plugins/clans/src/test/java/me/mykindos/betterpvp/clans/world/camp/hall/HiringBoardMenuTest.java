package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.SettlerCards;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.CampRecruitment;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.RecruitConfig;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The hiring board: who is looking for work and at what price, and a paid new set.
 */
class HiringBoardMenuTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    /** Two candidates sit in the middle of the second row. */
    private static final int FIRST = 12;
    private static final int REROLL = 26;

    private PluginHarness<Clans, ClansComponent> harness;
    private final HallMenus menus = mock(HallMenus.class);
    private final CampRecruitment recruitment = mock(CampRecruitment.class);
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
        final RecruitConfig config = mock(RecruitConfig.class);
        when(config.getReroll()).thenReturn(500L);
        when(menus.getRecruitment()).thenReturn(recruitment);
        when(menus.getRecruitConfig()).thenReturn(config);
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
