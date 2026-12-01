package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.CampProfessions;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.SettlerCards;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.CampProsperity;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.settler.Profession;
import me.mykindos.betterpvp.core.world.settler.ProfessionRegistry;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.settler.SettlerState;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The camp's roster: everyone who lives there, how full the camp is, and the profession and state filters.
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
        ada = settler("Ada", CampProfessions.BUILDER, SettlerState.WORKING, 10);
        bo = settler("Bo", CampProfessions.FARMER, SettlerState.STRIKING, -20);
        cy = settler("Cy", null, SettlerState.IDLE, 4);
        roster.getSettlers().addAll(List.of(ada, bo, cy));

        final SettlerService settlers = mock(SettlerService.class);
        when(settlers.roster(CAMP)).thenReturn(Optional.of(roster));
        when(settlers.populationCap(CAMP)).thenReturn(10);
        when(settlers.workingCap(CAMP, CampProfessions.BUILDER)).thenReturn(OptionalInt.of(2));
        when(settlers.workingCap(CAMP, CampProfessions.FARMER)).thenReturn(OptionalInt.empty());
        final ProfessionRegistry professions = mock(ProfessionRegistry.class);
        final List<Profession> all = List.of(profession(CampProfessions.BUILDER), profession(CampProfessions.FARMER));
        when(professions.all()).thenReturn(all);
        when(professions.find(anyString())).thenReturn(Optional.empty());
        final CampProsperity prosperity = mock(CampProsperity.class);
        when(prosperity.of(CAMP)).thenReturn(12);
        when(menus.getSettlers()).thenReturn(settlers);
        when(menus.getProfessions()).thenReturn(professions);
        when(menus.getProsperity()).thenReturn(prosperity);
        when(menus.getCards()).thenReturn(cards);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theSummaryCountsThePeopleTheWorkingCapsProsperityAndMorale() {
        final ItemView summary = view(open(0, 0), SUMMARY).orElseThrow();

        assertTrue(mentions(summary.getDisplayName(), "clans.camp.hall.settlers.population"));
        assertEquals(1, summary.getLore().stream()
                .filter(line -> mentions(line, "clans.camp.hall.settlers.working")).count(), "Only professions with a cap");
        assertTrue(loreMentions(summary, "clans.camp.prosperity.value"));
        assertTrue(loreMentions(summary, "clans.camp.hall.settlers.morale"));
    }

    @Test
    void everyoneIsShownUntilAFilterNarrowsIt() {
        assertEquals(List.of("Ada", "Bo", "Cy"), names(open(0, 0)));
        assertEquals(List.of("Ada"), names(open(1, 0)), "Builders");
        assertEquals(List.of("Cy"), names(open(3, 0)), "No profession");
        assertEquals(List.of("Bo"), names(open(0, 3)), "On strike");
        assertEquals(List.of(), names(open(1, 3)), "Striking builders");
    }

    @Test
    void clickingASettlerOpensTheirCard() {
        final SettlerRosterMenu menu = open(0, 0);

        click(menu, FIRST + 1, viewer, ClickType.LEFT);

        verify(cards).open(viewer, CAMP, bo.getId(), menu);
    }

    @Test
    void anEmptyCampShowsNobodyAndNoMorale() {
        roster.getSettlers().clear();

        final SettlerRosterMenu menu = open(0, 0);

        assertEquals(List.of(), names(menu));
        assertFalse(loreMentions(view(menu, SUMMARY).orElseThrow(), "clans.camp.hall.settlers.morale"));
    }

    private SettlerRosterMenu open(int profession, int state) {
        return new SettlerRosterMenu(menus, CAMP, null, profession, state);
    }

    private static List<String> names(SettlerRosterMenu menu) {
        final List<String> names = new ArrayList<>();
        for (int slot = FIRST; slot < FIRST + 36; slot++) {
            view(menu, slot).ifPresent(entry -> names.add(text(entry.getDisplayName())));
        }
        return names;
    }

    private static Settler settler(String name, String profession, SettlerState state, int morale) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName(name);
        settler.setProfession(profession);
        settler.setState(state);
        settler.setMorale(morale);
        return settler;
    }

    private static Profession profession(String id) {
        final Profession profession = mock(Profession.class);
        when(profession.getId()).thenReturn(id);
        when(profession.getKey()).thenReturn("clans.settler.profession." + id);
        return profession;
    }

}
