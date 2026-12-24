package me.mykindos.betterpvp.clans.world.camp.settler.menu;

import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.CampRecruitment;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.BackButton;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.SettlerResult;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.settler.SettlerSite;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.stubbing.Answer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.named;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.slotNamed;
import static me.mykindos.betterpvp.clans.testing.Messages.sent;
import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static me.mykindos.betterpvp.clans.testing.Messages.told;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettlerCardMenuTest {

    private static final SiteKey SITE = Camps.keyFor(42L);
    private static final String TAKE_OFF_CREW = "clans.settler.card.take_off_crew";

    private final SettlerCards cards = mock(SettlerCards.class);
    private final SettlerService service = mock(SettlerService.class);
    private final CrewMenus crews = mock(CrewMenus.class);
    private final Player player = mock(Player.class);
    private final Windowed previous = mock(Windowed.class);

    private MockedConstruction<BackButton> backButtons;

    @BeforeAll
    static void menus() {
        MenuProbe.load();
    }

    @AfterEach
    void tearDown() {
        backButtons.close();
    }

    @BeforeEach
    void setUp() {
        backButtons = mockConstruction(BackButton.class);
        when(cards.getService()).thenReturn(service);
        when(cards.getCrews()).thenReturn(crews);
        when(cards.allows(any(), any(), any())).thenReturn(true);
        when(service.unassign(any(Player.class), any(), any())).thenAnswer(done());
        when(service.dismiss(any(Player.class), any(), any())).thenAnswer(done());
    }

    private static Answer<SettlerResult> done() {
        return invocation -> SettlerResult.done(new Settler());
    }

    private static Settler settler(SettlerKind kind) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName("Tamsin Reed");
        settler.setRarity(SettlerRarity.RARE);
        settler.setKind(kind);
        return settler;
    }

    private SettlerCardMenu card(Settler settler) {
        return new SettlerCardMenu(cards, player, SITE, settler, previous);
    }

    @Test
    void ac1_theTopItemShowsNameRarityTagAndHistory() {
        final Settler settler = settler(SettlerKind.RESIDENT);
        settler.setHistory("clans.settler.history.dungeon");
        settler.setHistoryArgs(List.of("the Sunken Keep"));

        final ItemView identity = view(card(settler), 4).orElseThrow();

        assertEquals("Tamsin Reed", text(identity.getDisplayName()));
        assertEquals(SettlerRarity.RARE.getColor(), identity.getDisplayName().color());
        assertEquals(text(SettlerTags.rarity(SettlerRarity.RARE)), text(identity.getLore().get(0)));
        assertTrue(mentions(identity.getLore().get(1), "clans.settler.history.dungeon"));
        assertTrue(text(identity.getLore().get(1)).contains("the Sunken Keep"));

        settler.setHistory(null);
        assertEquals(1, view(card(settler), 4).orElseThrow().getLore().size(), "no history, no history line");
    }

    @Test
    void ac2_theKindItemShowsWhatTheSettlerDoes() {
        final ItemView worker = view(card(settler(SettlerKind.WORKER)), 11).orElseThrow();
        assertTrue(mentions(worker.getDisplayName(), "core.settler.kind.worker"));
        assertTrue(loreMentions(worker, "clans.settler.card.builds"));

        final ItemView resident = view(card(settler(SettlerKind.RESIDENT)), 11).orElseThrow();
        assertTrue(mentions(resident.getDisplayName(), "core.settler.kind.resident"));
        assertTrue(loreMentions(resident, "clans.settler.card.wanders"));
    }

    @Test
    void ac4_theWorkItemShowsStateAndWhereItWorks() {
        final Settler idle = settler(SettlerKind.WORKER);
        assertTrue(mentions(view(card(idle), 15).orElseThrow().getDisplayName(), "clans.settler.card.state.idle"));
        assertTrue(view(card(idle), 15).orElseThrow().getLore().isEmpty());

        final Settler worker = settler(SettlerKind.WORKER);
        worker.setAssignment(UUID.randomUUID().toString());
        final ItemView building = view(card(worker), 15).orElseThrow();
        assertTrue(mentions(building.getDisplayName(), "clans.settler.card.state.working"));
        assertTrue(loreMentions(building, "clans.settler.card.workplace.construction"));
    }

    @Test
    void ac7_aWorkersCrewsButtonOpensItsCrewOrTheJobs() {
        final Settler worker = settler(SettlerKind.WORKER);
        final SettlerCardMenu free = card(worker);
        click(free, "clans.settler.card.crews", player);
        verify(crews).openJobs(player, free);

        final UUID structure = UUID.randomUUID();
        worker.setAssignment(structure.toString());
        final SettlerCardMenu busy = card(worker);
        click(busy, "clans.settler.card.crews", player);
        verify(crews).openCrew(player, structure, busy);

        final SettlerCardMenu wanderer = card(settler(SettlerKind.RESIDENT));
        assertFalse(slotNamed(wanderer, "clans.settler.card.crews").isPresent());
    }

    @Test
    void ac8_anAssignedWorkerCanBeTakenOffItsCrew() {
        final Settler worker = settler(SettlerKind.WORKER);
        worker.setAssignment(UUID.randomUUID().toString());

        click(card(worker), TAKE_OFF_CREW, player);

        verify(service).unassign(player, SITE, worker.getId());
        verify(cards).after(eq(player), eq(SITE), eq(worker.getId()), any(), eq(previous));
    }

    @Test
    void ac8_takingAWorkerOffARunningJobShowsTheJobRunningRefusal() {
        final Settler worker = settler(SettlerKind.WORKER);
        final String job = UUID.randomUUID().toString();
        worker.setAssignment(job);
        final Roster roster = new Roster();
        roster.getSettlers().add(worker);
        final SettlerSite site = mock(SettlerSite.class);
        when(site.roster(SITE)).thenReturn(Optional.of(roster));
        when(site.allows(any(), any(), any())).thenReturn(true);
        when(site.jobRunning(SITE, worker)).thenReturn(true);
        final SettlerService realService = new SettlerService();
        realService.register(SITE.getSiteId(), site);
        final SettlerCards real = spy(MenuProbe.build(SettlerCards.class, realService, crews));
        doNothing().when(real).open(player, SITE, worker.getId(), previous);

        click(new SettlerCardMenu(real, player, SITE, worker, previous), TAKE_OFF_CREW, player);

        assertTrue(told(player, "core.settler.job_running"));
        assertEquals(job, worker.getAssignment(), "the Worker stays on its job");
        verify(real).open(player, SITE, worker.getId(), previous);
    }

    @Test
    void ac8_aWorkerOnNoJobHasNoTakeOffButton() {
        assertFalse(slotNamed(card(settler(SettlerKind.WORKER)), TAKE_OFF_CREW).isPresent());
        assertFalse(slotNamed(card(settler(SettlerKind.RESIDENT)), TAKE_OFF_CREW).isPresent());
    }

    @Test
    void ac9_dismissNeedsAShiftClick() {
        final Settler settler = settler(SettlerKind.RESIDENT);
        final SettlerCardMenu card = card(settler);
        final int slot = slotNamed(card, "clans.settler.card.dismiss").orElseThrow();

        click(card, slot, player, ClickType.LEFT);
        verify(service, never()).dismiss(any(Player.class), any(), any());

        click(card, slot, player, ClickType.SHIFT_LEFT);
        verify(service).dismiss(player, SITE, settler.getId());
        verify(player).closeInventory();
        verify(cards).tell(eq(player), argThat(message -> mentions(message, "clans.settler.card.dismissed")));
    }

    @Test
    void ac9_aRefusedDismissalTellsTheReasonAndReopens() {
        final Settler settler = settler(SettlerKind.WORKER);
        final SettlerResult refused = SettlerResult.refused("core.settler.job_running");
        when(service.dismiss(player, SITE, settler.getId())).thenReturn(refused);
        final SettlerCardMenu card = card(settler);

        click(card, slotNamed(card, "clans.settler.card.dismiss").orElseThrow(), player, ClickType.SHIFT_LEFT);

        verify(cards).after(player, SITE, settler.getId(), refused, previous);
        verify(player, never()).closeInventory();
    }

    @Test
    void ac10_takingOffACrewNeedsTheAssignPermission() {
        when(cards.allows(player, SITE, SettlerAction.ASSIGN)).thenReturn(false);
        final Settler worker = settler(SettlerKind.WORKER);
        worker.setAssignment(UUID.randomUUID().toString());
        final SettlerCardMenu card = card(worker);

        final ItemView takeOff = named(card, TAKE_OFF_CREW);
        assertEquals(NamedTextColor.GRAY, takeOff.getDisplayName().color());
        assertTrue(loreMentions(takeOff, "clans.settler.card.not_allowed"));
        assertTrue(takeOff.getClickActions().isEmpty());
        click(card, TAKE_OFF_CREW, player);

        verify(service, never()).unassign(any(Player.class), any(), any());
        verify(cards, never()).after(any(), any(), any(), any(), any());
    }

    @Test
    void ac11_aSuccessAndARefusalBothReopenTheCard() {
        final UUID settlerId = UUID.randomUUID();
        final SettlerCards real = spy(MenuProbe.build(SettlerCards.class));
        doNothing().when(real).open(player, SITE, settlerId, previous);

        real.after(player, SITE, settlerId, SettlerResult.done(new Settler()), previous);
        assertTrue(sent(player).isEmpty(), "a success says nothing");
        verify(real).open(player, SITE, settlerId, previous);

        real.after(player, SITE, settlerId, SettlerResult.refused("core.settler.job_running"), previous);
        assertTrue(told(player, "core.settler.job_running"));
        verify(real, times(2)).open(player, SITE, settlerId, previous);
    }

    @Test
    void ac11_aRefusalIsToldAndACardForAGoneSettlerDoesNotOpen() {
        final SettlerService realService = mock(SettlerService.class);
        when(realService.roster(SITE)).thenReturn(Optional.of(new Roster()));
        final SettlerCards real = MenuProbe.build(SettlerCards.class, realService,
                mock(CampRecruitment.class), crews);

        real.after(player, SITE, UUID.randomUUID(), SettlerResult.refused("core.settler.job_running"), null);

        assertTrue(told(player, "core.settler.job_running"));
        verify(player, never()).openInventory(any(Inventory.class));
    }

    @Test
    void ac11_actionsAreAllowedOnlyWhereTheSiteIsLoaded() {
        final SettlerService realService = mock(SettlerService.class);
        when(realService.site(SITE)).thenReturn(Optional.empty());
        final SettlerCards real = MenuProbe.build(SettlerCards.class, realService);

        assertFalse(real.allows(player, SITE, SettlerAction.ASSIGN));
    }
}
