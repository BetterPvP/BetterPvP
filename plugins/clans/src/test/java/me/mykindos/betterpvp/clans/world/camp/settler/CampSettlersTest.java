package me.mykindos.betterpvp.clans.world.camp.settler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.generator.blueprint.ModelBlueprint;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampConstruction;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.SettlerCards;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureShapes;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.mapper.RegionIndex;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CampSettlersTest {

    private static final long CLAN = 42;
    private static final SiteKey SITE = Camps.keyFor(CLAN);

    private final Camp camp = new Camp();
    private final CampStore store = mock(CampStore.class);
    private final SettlerConfig config = ShippedSettlers.config();
    private final SettlerService service = mock(SettlerService.class);
    private final CampPermissions permissions = mock(CampPermissions.class);
    private final StructureShapes shapes = mock(StructureShapes.class);
    private final SettlerCards cards = mock(SettlerCards.class);
    private final World world = mock(World.class);
    private final RegionIndex regions = mock(RegionIndex.class);
    private final StructureStatusTracker construction = mock(StructureStatusTracker.class);
    private final AtomicLong now = new AtomicLong(1_000);
    private CampSettlers settlers;

    @BeforeEach
    void setUp() {
        when(store.cached(CLAN)).thenReturn(Optional.of(camp));
        when(construction.now()).thenAnswer(invocation -> now.get());
        settlers = new CampSettlers(store, config, service, permissions, shapes, cards, construction);
    }

    private PlacedStructure place(String type, int stage, StructureCondition condition) {
        final PlacedStructure structure = new PlacedStructure(UUID.randomUUID(), type,
                new StructurePosition(0, 64, 0, 0), condition);
        structure.setStage(stage);
        camp.getHolding().getStructures().add(structure);
        return structure;
    }

    private static Settler settler(SettlerKind kind) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setRarity(SettlerRarity.COMMON);
        settler.setKind(kind);
        return settler;
    }

    @Test
    void ac1_theGreatHallStageSetsThePopulation() {
        assertEquals(0, settlers.populationCap(SITE), "no Great Hall");

        final PlacedStructure hall = place(CampConstruction.GREAT_HALL, 0, StructureCondition.UNDER_CONSTRUCTION);
        assertEquals(0, settlers.populationCap(SITE), "still under construction");
        hall.setCondition(StructureCondition.NOT_PLACED);
        assertEquals(0, settlers.populationCap(SITE), "not placed");

        hall.setCondition(StructureCondition.ACTIVE);
        assertEquals(6, settlers.populationCap(SITE));
        hall.setStage(1);
        assertEquals(12, settlers.populationCap(SITE));
        hall.setStage(2);
        assertEquals(20, settlers.populationCap(SITE));
        hall.setStage(5);
        assertEquals(20, settlers.populationCap(SITE), "later stages keep the last value");
    }

    @Test
    void ac1_laterStagesKeepTheLastValue() {
        assertEquals(4, SettlerConfig.byStage(List.of(2, 3, 4), 5));
        assertEquals(0, SettlerConfig.byStage(List.of(2, 3, 4), -1));
        assertEquals(0, SettlerConfig.byStage(List.of(), 1));
    }

    @Test
    void ac2_theWorkerCapFollowsTheGreatHallAndEachWorkshopStage() {
        final PlacedStructure hall = place(CampConstruction.GREAT_HALL, 0, StructureCondition.ACTIVE);
        assertEquals(2, settlers.workerCap(SITE));
        hall.setStage(1);
        assertEquals(3, settlers.workerCap(SITE));
        hall.setStage(2);
        assertEquals(4, settlers.workerCap(SITE));

        hall.setStage(0);
        final PlacedStructure workshop = place(CampStructures.WORKSHOP, 0, StructureCondition.UNDER_CONSTRUCTION);
        assertEquals(2, settlers.workerCap(SITE),
                "a Workshop under construction adds nothing");
        workshop.setCondition(StructureCondition.ACTIVE);
        assertEquals(3, settlers.workerCap(SITE));
        workshop.setStage(1);
        assertEquals(4, settlers.workerCap(SITE));
    }

    @Test
    void ac36_settlersGatherAtTheGreatHallsPointOrOnTopOfIt() {
        assertTrue(settlers.home(SITE, world, regions).isEmpty());

        final PlacedStructure hall = place(CampConstruction.GREAT_HALL, 0, StructureCondition.ACTIVE);
        when(shapes.point(world, hall, CampSettlers.HOME_POINT)).thenReturn(Optional.empty());
        assertEquals(new Location(world, 0.5, 65, 0.5), settlers.home(SITE, world, regions).orElseThrow());

        final Location marked = new Location(world, 4, 66, 4);
        when(shapes.point(world, hall, CampSettlers.HOME_POINT)).thenReturn(Optional.of(marked));
        assertEquals(marked, settlers.home(SITE, world, regions).orElseThrow());

        hall.setCondition(StructureCondition.NOT_PLACED);
        assertTrue(settlers.home(SITE, world, regions).isEmpty(), "a Great Hall not placed is no home");
    }

    @Test
    void aCrewWorksAtItsOwnSpotsAroundTheStructure() {
        ground(63);
        final PlacedStructure workshop = place(CampStructures.WORKSHOP, 0, StructureCondition.UNDER_CONSTRUCTION);
        workshop.setJob(Job.start(JobKind.BUILD, Duration.ofHours(1), ResourceCost.NONE, 0, 0));
        final BoundingBox bounds = new BoundingBox(0, 64, 0, 9, 72, 7);
        when(shapes.boundsOf(world, CampStructures.WORKSHOP, 0, workshop.getPosition())).thenReturn(Optional.of(bounds));
        final Location from = new Location(world, 30, 64, 30);

        final List<Location> spots = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            final Settler worker = settler(SettlerKind.WORKER);
            worker.setAssignment(workshop.getId().toString());
            assertTrue(settlers.wayToWork(SITE, world, regions, worker, from).isEmpty(), "not on the crew");
            workshop.getJob().getStaff().add(worker.getId());
            spots.add(settlers.wayToWork(SITE, world, regions, worker, from).getLast());
            assertFalse(bounds.contains(spots.getLast().toVector()));
        }
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < i; j++) {
                assertTrue(spots.get(i).distance(spots.get(j)) >= 1.5);
            }
        }

        workshop.getJob().getStaff().removeFirst();
        final Settler next = settler(SettlerKind.WORKER);
        next.setAssignment(workshop.getId().toString());
        workshop.getJob().getStaff().add(next.getId());
        assertEquals(spots.getFirst(), settlers.wayToWork(SITE, world, regions, next, from).getLast(),
                "the others keep theirs, so the free one is taken");

        final Settler lost = settler(SettlerKind.WORKER);
        lost.setAssignment("nowhere");
        assertTrue(settlers.wayToWork(SITE, world, regions, lost, from).isEmpty());
    }

    private void ground(int floorY) {
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(invocation -> WorkRingTest.block(invocation.getArgument(1), floorY));
    }

    private Settler workerOn(PlacedStructure structure) {
        final Settler worker = settler(SettlerKind.WORKER);
        worker.setAssignment(structure.getId().toString());
        structure.getJob().getStaff().add(worker.getId());
        return worker;
    }

    private PlacedStructure underConstruction() {
        final PlacedStructure structure = place(CampStructures.WORKSHOP, 0, StructureCondition.UNDER_CONSTRUCTION);
        structure.setJob(Job.start(JobKind.BUILD, Duration.ofMinutes(10), ResourceCost.NONE, 0, 0));
        return structure;
    }

    @Test
    void ac38_aWorkerIsLockedWhileItsJobRunsByTheConstructionClock() {
        final PlacedStructure structure = underConstruction();
        final Settler worker = workerOn(structure);

        assertTrue(settlers.jobRunning(SITE, worker));

        now.set(Duration.ofMinutes(11).toMillis());
        assertFalse(settlers.jobRunning(SITE, worker), "a finished job no longer holds its crew");
    }

    @Test
    void ac38_aWorkerOnAPausedJobCanBeTakenOff() {
        final PlacedStructure structure = underConstruction();
        final Settler worker = workerOn(structure);

        structure.getJob().hold("crew", now.get());
        assertFalse(settlers.jobRunning(SITE, worker));

        structure.getJob().release("crew", now.get());
        assertTrue(settlers.jobRunning(SITE, worker));
    }

    @Test
    void ac38_onlyAWorkerOnTheCrewIsLocked() {
        final PlacedStructure structure = underConstruction();
        final Settler worker = workerOn(structure);
        structure.getJob().getStaff().clear();
        assertFalse(settlers.jobRunning(SITE, worker), "not on the crew");

        assertFalse(settlers.jobRunning(SITE, settler(SettlerKind.WORKER)), "no assignment");
    }

    @Test
    void ac39_settlerActionsFollowTheCampsRankPermissions() {
        final Player player = mock(Player.class);
        when(permissions.allows(player, CLAN, SettlerAction.ASSIGN)).thenReturn(true);
        when(permissions.allows(player, CLAN, SettlerAction.DISMISS)).thenReturn(false);

        assertTrue(settlers.allows(player, SITE, SettlerAction.ASSIGN));
        assertFalse(settlers.allows(player, SITE, SettlerAction.DISMISS));
    }

    @Test
    void ac39_clickingASettlerOpensItsCardWhateverTheRank() {
        final Player player = mock(Player.class);
        for (SettlerAction action : SettlerAction.values()) {
            when(permissions.allows(player, CLAN, action)).thenReturn(false);
        }
        final Settler settler = settler(SettlerKind.RESIDENT);
        settlers.interact(player, SITE, settler);
        verify(cards).open(player, SITE, settler.getId());
    }

    @Test
    void ac40_itRegistersWithTheServiceAndTheRosterIsTheCamps() {
        verify(service).register(Camps.SITE_ID, settlers);
        assertEquals(camp.getRoster(), settlers.roster(SITE).orElseThrow());

        settlers.changed(SITE);
        verify(store).changed(CLAN);
    }

    @Test
    void ac40_theRosterRidesOnTheCampRecord() throws Exception {
        final Settler settler = settler(SettlerKind.WORKER);
        settler.setName("Hal Two-Coats");
        settler.setRarity(SettlerRarity.LEGENDARY);
        camp.getRoster().getSettlers().add(settler);

        final ObjectMapper mapper = new ObjectMapper();
        final Camp read = mapper.readValue(mapper.writeValueAsString(camp), Camp.class);
        assertEquals(settler, read.getRoster().find(settler.getId()).orElseThrow());

        final Camp old = mapper.readValue("{\"resources\":{\"wood\":5}}", Camp.class);
        assertEquals(0, old.getRoster().size(), "a record written before settlers existed has an empty roster");
    }

    @Test
    void ac44_aMissingModelMeansTheDefaultLookAndAMissingSkinTheDefaultSkin() {
        final Settler worker = settler(SettlerKind.WORKER);
        final SettlerLook own = config.look(SettlerKind.WORKER, SettlerRarity.COMMON);
        try (MockedStatic<ModelEngineAPI> modelEngine = Mockito.mockStatic(ModelEngineAPI.class)) {
            modelEngine.when(() -> ModelEngineAPI.getBlueprint(anyString())).thenReturn(mock(ModelBlueprint.class));
            assertEquals(own, settlers.look(SITE, worker));

            modelEngine.when(() -> ModelEngineAPI.getBlueprint("settler_builder")).thenReturn(null);
            assertEquals(own.withSkin(config.defaultLook().getSkin()), settlers.look(SITE, worker), "skin missing");

            modelEngine.when(() -> ModelEngineAPI.getBlueprint("settler_builder")).thenReturn(mock(ModelBlueprint.class));
            modelEngine.when(() -> ModelEngineAPI.getBlueprint("scene_market_1")).thenReturn(null);
            assertEquals(config.defaultLook(), settlers.look(SITE, worker), "model missing");
        }
    }
}
