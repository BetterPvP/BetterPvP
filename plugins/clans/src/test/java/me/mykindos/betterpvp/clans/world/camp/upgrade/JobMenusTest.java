package me.mykindos.betterpvp.clans.world.camp.upgrade;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.menu.StructureMenus;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructure;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.settler.crew.CrewRule;
import me.mykindos.betterpvp.core.world.settler.crew.CrewTallies;
import me.mykindos.betterpvp.core.world.settler.crew.CrewTally;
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

import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreText;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.opened;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** What the Workshop's Job board and Crew report show about the camp's jobs and who works them. */
class JobMenusTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final long MINUTE = 60_000L;
    private static final int NOTICE = 22;
    private static final int FIRST_WORKER = 18;

    private PluginHarness<Clans, ClansComponent> harness;
    private PlayerMock viewer;
    private final StructureCatalogue catalogue = mock(StructureCatalogue.class);
    private final Holding holding = new Holding();
    private final Settler hal = worker("Hal Low");

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Leader");
        final CampStructure type = mock(CampStructure.class);
        when(type.getIcon()).thenReturn(Material.CRAFTING_TABLE);
        when(type.getDisplayName()).thenReturn(Component.text("Workshop"));
        when(type.stageName(anyInt())).thenAnswer(call -> Component.text("stage " + call.getArgument(0)));
        when(type.upgradeName(anyString())).thenAnswer(call -> Component.text("upgrade " + call.getArgument(0)));
        when(catalogue.find(CampStructures.WORKSHOP)).thenReturn(Optional.of(type));
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theJobBoardShowsEachJobsStateAndItsWorkers() {
        final JobBoard board = mock(JobBoard.class);
        final CrewRule crews = mock(CrewRule.class);
        when(board.getCatalogue()).thenReturn(catalogue);
        when(board.getCrews()).thenReturn(crews);
        final PlacedStructure ready = working(JobKind.REPAIR, 1);
        final PlacedStructure running = working(JobKind.ADVANCE, 10);
        final PlacedStructure waiting = working(JobKind.FIT_UPGRADE, 10);
        waiting.getJob().setUpgrade("job_board");
        waiting.getJob().hold(CrewRule.ID, 0);
        final PlacedStructure sieged = working(JobKind.MOVE, 10);
        sieged.getJob().hold("siege", MINUTE);
        when(crews.crew(CAMP, running.getJob())).thenReturn(List.of(hal));
        when(crews.minimum(waiting, waiting.getJob())).thenReturn(2);
        when(board.entries(CAMP)).thenReturn(JobBoard.entries(holding, 2 * MINUTE));

        final JobBoardMenu menu = new JobBoardMenu(board, CAMP, null);

        assertTrue(loreMentions(item(menu, 0), "clans.camp.upgrade.job_board.ready"));
        assertTrue(loreMentions(item(menu, 0), "clans.camp.upgrade.job_board.no_workers"));
        assertTrue(loreMentions(item(menu, 1), "clans.camp.upgrade.job_board.running"));
        assertTrue(loreText(item(menu, 1)).contains("Hal Low"));
        final List<ItemView> paused = List.of(item(menu, 2), item(menu, 3));
        assertEquals(1, paused.stream().filter(item -> loreMentions(item, "clans.camp.upgrade.job_board.paused")).count());
        final ItemView short2 = paused.stream()
                .filter(item -> loreMentions(item, "clans.camp.upgrade.job_board.paused_crew")).findFirst().orElseThrow();
        assertTrue(loreText(short2).contains("2"), "how many Workers are missing");
        assertTrue(loreText(short2).contains("upgrade job_board"));
    }

    @Test
    void clickingAJobOpensItsStructure() {
        final JobBoard board = mock(JobBoard.class);
        final StructureMenus structures = mock(StructureMenus.class);
        when(board.getCatalogue()).thenReturn(catalogue);
        when(board.getCrews()).thenReturn(mock(CrewRule.class));
        when(board.getStructureMenus()).thenReturn(structures);
        final PlacedStructure running = working(JobKind.BUILD, 10);
        when(board.entries(CAMP)).thenReturn(JobBoard.entries(holding, 0));

        click(new JobBoardMenu(board, CAMP, null), 0, viewer, ClickType.LEFT);

        verify(structures).openActions(eq(viewer), eq(CAMP), eq(running.getId()), any());
    }

    @Test
    void anEmptyJobBoardSaysSo() {
        final JobBoard board = mock(JobBoard.class);
        when(board.entries(CAMP)).thenReturn(List.of());

        assertTrue(mentions(item(new JobBoardMenu(board, CAMP, null), NOTICE).getDisplayName(),
                "clans.camp.upgrade.job_board.none"));
    }

    @Test
    void theCrewReportShowsWhatEachWorkerDid() {
        final PlacedStructure structure = working(JobKind.ADVANCE, 10);
        final CrewTally tally = new CrewTally(structure, structure.getJob(), 0);
        final UUID left = UUID.randomUUID();
        tally.sample(Map.of(hal.getId(), 3.0, left, 1.0), 0.4, false, 4 * MINUTE);

        final CrewReportMenu menu = report(tally);
        assertTrue(loreMentions(item(menu, 0), "clans.camp.upgrade.crew_report.running"));
        assertTrue(item(menu, 0).isGlow());
        click(menu, 0, viewer, ClickType.LEFT);

        final AbstractGui job = opened(viewer);
        final List<ItemView> workers = List.of(item(job, FIRST_WORKER), item(job, FIRST_WORKER + 1));
        final ItemView known = workers.stream().filter(item -> "Hal Low".equals(text(item.getDisplayName())))
                .findFirst().orElseThrow();
        assertTrue(loreText(known).contains("75%"));
        final ItemView gone = workers.stream()
                .filter(item -> mentions(item.getDisplayName(), "clans.camp.upgrade.crew_report.gone"))
                .findFirst().orElseThrow();
        assertTrue(loreText(gone).contains("25%"));
    }

    @Test
    void aFinishedJobNobodyWorkedSaysSo() {
        final PlacedStructure structure = working(JobKind.REPAIR, 1);
        final CrewTally tally = new CrewTally(structure, structure.getJob(), 0);
        tally.finish(Map.of(), 1, MINUTE);

        final CrewReportMenu menu = report(tally);
        assertTrue(loreMentions(item(menu, 0), "clans.camp.upgrade.crew_report.finished"));
        assertFalse(item(menu, 0).isGlow());
        click(menu, 0, viewer, ClickType.LEFT);

        assertTrue(mentions(item(opened(viewer), NOTICE).getDisplayName(),
                "clans.camp.upgrade.crew_report.no_workers"));
        assertTrue(mentions(item(report(), NOTICE).getDisplayName(), "clans.camp.upgrade.crew_report.none"));
    }

    private CrewReportMenu report(CrewTally... tallies) {
        final CrewReport report = mock(CrewReport.class);
        final CrewTallies counted = mock(CrewTallies.class);
        final SettlerService settlers = mock(SettlerService.class);
        final Roster roster = new Roster();
        roster.getSettlers().add(hal);
        when(settlers.roster(CAMP)).thenReturn(Optional.of(roster));
        when(counted.tallies(CAMP)).thenReturn(List.of(tallies));
        when(report.getTallies()).thenReturn(counted);
        when(report.getSettlers()).thenReturn(settlers);
        when(report.getCatalogue()).thenReturn(catalogue);
        return new CrewReportMenu(report, CAMP, null);
    }

    private PlacedStructure working(JobKind kind, long minutes) {
        final PlacedStructure structure = new PlacedStructure(UUID.randomUUID(), CampStructures.WORKSHOP,
                new StructurePosition(0, 64, 0, 0), StructureCondition.ACTIVE);
        structure.setJob(Job.start(kind, Duration.ofMinutes(minutes), ResourceCost.NONE, 1, 0));
        holding.getStructures().add(structure);
        return structure;
    }

    private static ItemView item(AbstractGui menu, int slot) {
        return view(menu, slot).orElseThrow();
    }

    private static Settler worker(String name) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName(name);
        settler.setRarity(SettlerRarity.RARE);
        settler.setKind(SettlerKind.WORKER);
        return settler;
    }
}
