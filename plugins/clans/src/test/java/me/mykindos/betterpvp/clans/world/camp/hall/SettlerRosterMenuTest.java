package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.SettlerCards;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.CampProsperity;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The camp's roster: everyone who lives there, how full the camp is, and the kind and state filters.
 */
class SettlerRosterMenuTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final int SUMMARY = 4;
    private static final int FIRST = 9;

    private PluginHarness<Clans, ClansComponent> harness;
    private final HallMenus menus = mock(HallMenus.class);
    private final SettlerCards cards = mock(SettlerCards.class);
    private final Roster roster = new Roster();
    private PlayerMock viewer;
    private Settler ada;
    private Settler bo;
    private Settler cy;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Leader");
        ada = settler("Ada", SettlerKind.WORKER, "job");
        bo = settler("Bo", SettlerKind.WORKER, null);
        cy = settler("Cy", SettlerKind.RESIDENT, null);
        roster.getSettlers().addAll(List.of(ada, bo, cy));

        final SettlerService settlers = mock(SettlerService.class);
        when(settlers.roster(CAMP)).thenReturn(Optional.of(roster));
        when(settlers.populationCap(CAMP)).thenReturn(10);
        when(settlers.workerCap(CAMP)).thenReturn(3);
        final CampProsperity prosperity = mock(CampProsperity.class);
        when(prosperity.of(CAMP)).thenReturn(12);
        when(menus.getSettlers()).thenReturn(settlers);
        when(menus.getProsperity()).thenReturn(prosperity);
        when(menus.getCards()).thenReturn(cards);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theSummaryCountsThePeopleTheWorkersAndProsperity() {
        final ItemView summary = view(open(0, 0), SUMMARY).orElseThrow();

        assertTrue(mentions(summary.getDisplayName(), "clans.camp.hall.settlers.population"));
        final String workers = summary.getLore().stream()
                .filter(line -> mentions(line, "clans.camp.hall.settlers.workers"))
                .map(line -> text(line)).findFirst().orElseThrow();
        assertTrue(workers.contains("2") && workers.contains("3"), workers);
        assertTrue(loreMentions(summary, "clans.camp.prosperity.value"));
    }

    @Test
    void everyoneIsShownUntilAFilterNarrowsIt() {
        assertEquals(List.of("Ada", "Bo", "Cy"), names(open(0, 0)));
        assertEquals(List.of("Ada", "Bo"), names(open(1, 0)), "Workers");
        assertEquals(List.of("Cy"), names(open(2, 0)), "Residents");
        assertEquals(List.of("Bo", "Cy"), names(open(0, 2)), "Idle");
        assertEquals(List.of("Bo"), names(open(1, 2)), "Idle Workers");
    }

    @Test
    void clickingASettlerOpensTheirCard() {
        final SettlerRosterMenu menu = open(0, 0);

        click(menu, FIRST + 1, viewer, ClickType.LEFT);

        verify(cards).open(viewer, CAMP, bo.getId(), menu);
    }

    @Test
    void anEmptyCampShowsNobody() {
        roster.getSettlers().clear();

        final SettlerRosterMenu menu = open(0, 0);

        assertEquals(List.of(), names(menu));
    }

    private SettlerRosterMenu open(int kind, int state) {
        return new SettlerRosterMenu(menus, CAMP, null, kind, state);
    }

    private static List<String> names(SettlerRosterMenu menu) {
        final List<String> names = new ArrayList<>();
        for (int slot = FIRST; slot < FIRST + 36; slot++) {
            view(menu, slot).ifPresent(entry -> names.add(text(entry.getDisplayName())));
        }
        return names;
    }

    private static Settler settler(String name, SettlerKind kind, String assignment) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName(name);
        settler.setKind(kind);
        settler.setAssignment(assignment);
        return settler;
    }

}
