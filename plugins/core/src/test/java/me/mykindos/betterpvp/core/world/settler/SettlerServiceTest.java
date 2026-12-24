package me.mykindos.betterpvp.core.world.settler;

import com.fasterxml.jackson.databind.ObjectMapper;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

class SettlerServiceTest {

    private static final SiteKey CAMP = SiteKey.of("camp", 7);
    private static final long DAY = 24L * 60 * 60 * 1000;

    private final AtomicLong now = new AtomicLong(1_000);
    private final List<Event> events = new ArrayList<>();
    private final FakeSite site = new FakeSite();
    private final Player player = mock(Player.class);

    private MockedStatic<Bukkit> bukkit;
    private SettlerService service;

    @BeforeEach
    void setUp() {
        final PluginManager plugins = mock(PluginManager.class);
        doAnswer(invocation -> events.add(invocation.getArgument(0))).when(plugins).callEvent(any());
        bukkit = Mockito.mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);

        service = new SettlerService(now::get);
        service.register("camp", site);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    private static Settler settler(SettlerKind kind) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName("Tamsin Reed");
        settler.setKind(kind);
        return settler;
    }

    private Settler granted(SettlerKind kind) {
        return service.grant(CAMP, settler(kind)).getSettler();
    }

    private static String reason(SettlerResult result) {
        assertFalse(result.isSuccess(), "expected a refusal");
        return ((TranslatableComponent) result.getReason()).key();
    }

    private <T extends Event> List<T> fired(Class<T> type) {
        return events.stream().filter(type::isInstance).map(type::cast).toList();
    }

    @Test
    void ac1_settlersOnlyLiveWhereTheSiteIsRegisteredAndItsRosterLoaded() {
        final Settler builder = granted(SettlerKind.WORKER);
        final SiteKey elsewhere = SiteKey.of("elsewhere", 1);

        assertEquals("core.settler.not_loaded", reason(service.grant(elsewhere, settler(SettlerKind.WORKER))));
        assertEquals("core.settler.not_loaded", reason(service.assign(elsewhere, builder.getId(), "job-a")));
        assertEquals("core.settler.not_loaded", reason(service.unassign(elsewhere, builder.getId())));
        assertEquals("core.settler.not_loaded", reason(service.dismiss(elsewhere, builder.getId())));
        assertEquals("core.settler.not_loaded",
                reason(service.remove(elsewhere, builder.getId())));
        assertTrue(service.site(elsewhere).isEmpty());
        assertTrue(service.roster(elsewhere).isEmpty());
        assertEquals(0, service.populationCap(elsewhere));
        assertTrue(service.workerCap(elsewhere) == 0);

        site.loaded = false;
        assertEquals("core.settler.not_loaded", reason(service.grant(CAMP, settler(SettlerKind.WORKER))));
        assertEquals("core.settler.not_loaded", reason(service.assign(CAMP, builder.getId(), "job-a")));
        assertEquals("core.settler.not_loaded", reason(service.unassign(CAMP, builder.getId())));
        assertEquals("core.settler.not_loaded", reason(service.dismiss(CAMP, builder.getId())));
        assertEquals("core.settler.not_loaded",
                reason(service.remove(CAMP, builder.getId())));
        assertTrue(service.roster(CAMP).isEmpty());
    }

    @Test
    void ac2_everyChangeIsWrittenDownAndARefusalWritesNothing() {
        final Settler builder = granted(SettlerKind.WORKER);
        assertEquals(1, site.changes);
        service.assign(CAMP, builder.getId(), "job-a");
        assertEquals(2, site.changes);
        service.unassign(CAMP, builder.getId());
        assertEquals(3, site.changes);
        service.dismiss(CAMP, builder.getId());
        assertEquals(4, site.changes);

        final Settler farmer = granted(SettlerKind.RESIDENT);
        granted(SettlerKind.WORKER);
        final int before = site.changes;
        site.population = 2;

        assertFalse(service.grant(CAMP, settler(SettlerKind.RESIDENT)).isSuccess());
        assertFalse(service.assign(CAMP, farmer.getId(), "job-a").isSuccess());
        assertFalse(service.dismiss(CAMP, UUID.randomUUID()).isSuccess());
        assertFalse(service.unassign(CAMP, UUID.randomUUID()).isSuccess());

        assertEquals(before, site.changes);
        assertEquals(2, site.roster.size());
        assertNull(farmer.getAssignment());
        assertEquals(SettlerState.IDLE, farmer.getState());
    }

    @Test
    void ac3_aRosterSurvivesARoundTrip() throws Exception {
        final Settler builder = granted(SettlerKind.WORKER);
        builder.setHistory("history.dock");
        builder.setHistoryArgs(new ArrayList<>(List.of("Saltmere")));
        builder.setRarity(SettlerRarity.RARE);
        service.assign(CAMP, builder.getId(), "job-a");
        final Settler leaver = granted(SettlerKind.RESIDENT);
        now.set(5_000);
        service.remove(CAMP, leaver.getId());

        final ObjectMapper mapper = new ObjectMapper();
        final Roster read = mapper.readValue(mapper.writeValueAsString(site.roster), Roster.class);

        final Settler copy = read.find(builder.getId()).orElseThrow();
        assertEquals(builder, copy);
        assertEquals("Tamsin Reed", copy.getName());
        assertEquals(List.of("Saltmere"), copy.getHistoryArgs());
        assertEquals(SettlerState.WORKING, copy.getState());
        assertEquals("job-a", copy.getAssignment());
        assertEquals(1_000, copy.getJoinedAt());
        assertEquals(1, read.workers());
        assertEquals(site.roster.getSettlers(), read.getSettlers());
        assertEquals(site.roster.getDepartures(), read.getDepartures());
        assertEquals(new SettlerDeparture("Tamsin Reed", SettlerRarity.COMMON, 5_000),
                read.getDepartures().getFirst());
    }

    @Test
    void ac4_grantingIsRefusedWhenFullOrAlreadyThere() {
        site.population = 2;

        final Settler first = settler(SettlerKind.WORKER);
        assertTrue(service.grant(CAMP, first).isSuccess());
        assertFalse(service.grant(CAMP, first).isSuccess(), "a settler already on the roster is refused");
        assertEquals(1, site.roster.size());

        assertTrue(service.grant(CAMP, settler(SettlerKind.RESIDENT)).isSuccess());
        final SettlerResult full = service.grant(CAMP, settler(SettlerKind.RESIDENT));
        assertEquals("core.settler.population_full", reason(full));
        assertEquals(Component.text(2), ((TranslatableComponent) full.getReason()).arguments().getFirst().asComponent());
        assertEquals(2, site.roster.size());
    }

    @Test
    void ac5_aGrantedSettlerJoinsIdleAndUnassigned() {
        now.set(3_000);
        final Settler incoming = settler(SettlerKind.WORKER);
        incoming.setAssignment("job-a");

        final SettlerResult result = service.grant(CAMP, incoming);

        assertTrue(result.isSuccess());
        assertSame(incoming, site.roster.getSettlers().getFirst());
        assertEquals(SettlerState.IDLE, incoming.getState());
        assertNull(incoming.getAssignment());
        assertEquals(3_000, incoming.getJoinedAt());
        final List<SettlerJoinedEvent> joined = fired(SettlerJoinedEvent.class);
        assertEquals(1, joined.size());
        assertSame(incoming, joined.getFirst().getSettler());
        assertEquals(CAMP, joined.getFirst().getSite());
    }

    @Test
    void ac6_onlyWorkersWork() {
        final Settler worker = granted(SettlerKind.WORKER);
        final Settler resident = granted(SettlerKind.RESIDENT);

        assertTrue(service.assign(CAMP, worker.getId(), "job-a").isSuccess());
        assertEquals("core.settler.crew.not_worker", reason(service.assign(CAMP, resident.getId(), "job-a")));
        assertNull(resident.getAssignment());
    }

    @Test
    void aRecordFromBeforeKindsLoadsBuildersAsWorkersAndEveryoneElseAsResidents() throws Exception {
        final ObjectMapper mapper = new ObjectMapper();
        assertEquals(SettlerKind.WORKER, mapper.readValue("""
                {"name": "Hal", "profession": "builder", "specialty": "mason"}""", Settler.class).getKind());
        assertEquals(SettlerKind.RESIDENT, mapper.readValue("""
                {"name": "Hal", "profession": "farmer", "specialty": null}""", Settler.class).getKind());
        assertEquals(SettlerKind.RESIDENT, mapper.readValue("""
                {"name": "Hal", "profession": null}""", Settler.class).getKind());
        assertEquals(SettlerKind.RESIDENT, mapper.readValue("""
                {"name": "Hal"}""", Settler.class).getKind());
    }

    @Test
    void ac7_assigningFiresWithWhereItWasAndRepeatingItDoesNothing() {
        final Settler builder = granted(SettlerKind.WORKER);
        now.set(2_000);

        assertTrue(service.assign(CAMP, builder.getId(), "job-a").isSuccess());
        assertEquals(SettlerState.WORKING, builder.getState());
        assertEquals("job-a", builder.getAssignment());
        assertTrue(service.assign(CAMP, builder.getId(), "job-b").isSuccess());

        final int changes = site.changes;
        assertTrue(service.assign(CAMP, builder.getId(), "job-b").isSuccess());
        assertEquals(changes, site.changes);

        final List<SettlerAssignedEvent> assigned = fired(SettlerAssignedEvent.class);
        assertEquals(2, assigned.size());
        assertNull(assigned.get(0).getPrevious());
        assertEquals("job-a", assigned.get(1).getPrevious());
        assertEquals("job-b", assigned.get(1).getSettler().getAssignment());
    }

    @Test
    void ac8_theWorkerCapLimitsHowManyWorkersLiveHere() {
        site.workers = 1;
        granted(SettlerKind.WORKER);

        final SettlerResult full = service.grant(CAMP, settler(SettlerKind.WORKER));

        assertEquals("core.settler.workers_full", reason(full));
        assertEquals(Component.text(1), ((TranslatableComponent) full.getReason()).arguments().getFirst().asComponent());
        assertTrue(service.grant(CAMP, settler(SettlerKind.RESIDENT)).isSuccess(), "Residents have no cap of their own");
        site.workers = 2;
        assertTrue(service.grant(CAMP, settler(SettlerKind.WORKER)).isSuccess());
    }

    @Test
    void ac10_aSettlerOnARunningJobStaysUntilItEnds() {
        final Settler builder = granted(SettlerKind.WORKER);
        service.assign(CAMP, builder.getId(), "job-a");
        site.running.add(builder.getId());
        final int changes = site.changes;

        assertEquals("core.settler.job_running", reason(service.assign(CAMP, builder.getId(), "job-b")));
        assertEquals("core.settler.job_running", reason(service.unassign(CAMP, builder.getId())));
        assertEquals("core.settler.job_running", reason(service.dismiss(CAMP, builder.getId())));
        assertEquals("job-a", builder.getAssignment());
        assertEquals(SettlerState.WORKING, builder.getState());
        assertTrue(site.roster.find(builder.getId()).isPresent());
        assertEquals(changes, site.changes);
        assertTrue(site.runningAsked > 0, "the service asks the site whether the job is running");

        events.clear();
        assertTrue(service.assign(CAMP, builder.getId(), "job-a").isSuccess(),
                "assigning it to the job it is already on is not refused");
        assertEquals("job-a", builder.getAssignment());
        assertEquals(changes, site.changes);
        assertTrue(fired(SettlerAssignedEvent.class).isEmpty());

        site.running.clear();
        assertTrue(service.assign(CAMP, builder.getId(), "job-b").isSuccess());
        assertTrue(service.unassign(CAMP, builder.getId()).isSuccess());
        assertTrue(service.dismiss(CAMP, builder.getId()).isSuccess());
    }

    @Test
    void ac11_unassigningLeavesItIdle() {
        final Settler worker = granted(SettlerKind.WORKER);
        final Settler idle = granted(SettlerKind.WORKER);
        service.assign(CAMP, worker.getId(), "job-a");
        events.clear();

        assertTrue(service.unassign(CAMP, worker.getId()).isSuccess());
        assertEquals(SettlerState.IDLE, worker.getState());
        assertNull(worker.getAssignment());
        final List<SettlerAssignedEvent> assigned = fired(SettlerAssignedEvent.class);
        assertEquals(List.of("job-a"), assigned.stream().map(SettlerAssignedEvent::getPrevious).toList());

        final int changes = site.changes;
        assertTrue(service.unassign(CAMP, idle.getId()).isSuccess());
        assertEquals(changes, site.changes);
        assertEquals(1, fired(SettlerAssignedEvent.class).size());
    }

    @Test
    void ac12_playerActionsNeedTheSitesPermission() {
        final Settler builder = granted(SettlerKind.WORKER);
        site.allowed = false;

        service.assign(CAMP, builder.getId(), "job-a");
        assertEquals("core.settler.not_allowed", reason(service.unassign(player, CAMP, builder.getId())));
        assertEquals("job-a", builder.getAssignment());
        assertEquals("core.settler.not_allowed", reason(service.dismiss(player, CAMP, builder.getId())));
        assertTrue(site.roster.find(builder.getId()).isPresent());
        assertEquals(Set.of(SettlerAction.ASSIGN, SettlerAction.DISMISS), new HashSet<>(site.asked));

        site.allowed = true;
        assertTrue(service.unassign(player, CAMP, builder.getId()).isSuccess());
        assertTrue(service.dismiss(player, CAMP, builder.getId()).isSuccess());
    }

    @Test
    void ac13_leavingTakesItOffTheRosterForGood() {
        final Settler dismissed = granted(SettlerKind.WORKER);
        final Settler removed = granted(SettlerKind.RESIDENT);

        assertTrue(service.dismiss(CAMP, dismissed.getId()).isSuccess());
        assertTrue(service.remove(CAMP, removed.getId()).isSuccess());

        assertEquals(0, site.roster.size());
        final List<SettlerLeftEvent> left = fired(SettlerLeftEvent.class);
        assertEquals(List.of(dismissed, removed), left.stream().map(SettlerLeftEvent::getSettler).toList());
        assertEquals("core.settler.not_found", reason(service.dismiss(CAMP, dismissed.getId())));
        assertEquals("core.settler.not_found",
                reason(service.remove(CAMP, removed.getId())));
        assertEquals(2, fired(SettlerLeftEvent.class).size());
    }

    @Test
    void ac14_departuresAreRememberedForAWeek() {
        final Settler first = granted(SettlerKind.WORKER);
        first.setRarity(SettlerRarity.RARE);
        final Settler second = granted(SettlerKind.RESIDENT);
        final Settler third = granted(SettlerKind.RESIDENT);

        service.remove(CAMP, first.getId());
        now.set(1_000 + DAY);
        service.dismiss(CAMP, second.getId());

        assertEquals(List.of(new SettlerDeparture("Tamsin Reed", SettlerRarity.RARE, 1_000),
                        new SettlerDeparture("Tamsin Reed", SettlerRarity.COMMON, 1_000 + DAY)),
                site.roster.getDepartures());

        now.set(1_000 + 8 * DAY);
        service.remove(CAMP, third.getId());
        assertEquals(List.of(1_000 + DAY, 1_000 + 8 * DAY),
                site.roster.getDepartures().stream().map(SettlerDeparture::getAt).toList(),
                "departures older than a week are dropped");
    }

    @Test
    void ac10_removingIgnoresARunningJob() {
        final Settler builder = granted(SettlerKind.WORKER);
        service.assign(CAMP, builder.getId(), "job-a");
        site.running.add(builder.getId());

        assertTrue(service.remove(CAMP, builder.getId()).isSuccess());
        assertTrue(site.roster.find(builder.getId()).isEmpty());
    }

    @Test
    void ac15_aSettlerThatLeavesIsGoneAndTheEventCarriesIt() {
        final Settler builder = granted(SettlerKind.WORKER);
        service.assign(CAMP, builder.getId(), "job-a");

        service.remove(CAMP, builder.getId());

        assertTrue(site.roster.find(builder.getId()).isEmpty());
        assertEquals(0, site.roster.size());
        final SettlerLeftEvent left = fired(SettlerLeftEvent.class).getFirst();
        assertSame(builder, left.getSettler());
        assertEquals(CAMP, left.getSite());
    }

    private static final class FakeSite implements SettlerSite {

        private final Roster roster = new Roster();
        private final Set<UUID> running = new HashSet<>();
        private final List<SettlerAction> asked = new ArrayList<>();
        private int population = 10;
        private int workers = 10;
        private boolean loaded = true;
        private boolean allowed = true;
        private int changes;
        private int runningAsked;

        @Override
        public Optional<Roster> roster(SiteKey site) {
            return loaded ? Optional.of(roster) : Optional.empty();
        }

        @Override
        public void changed(SiteKey site) {
            changes++;
        }

        @Override
        public int populationCap(SiteKey site) {
            return population;
        }

        @Override
        public int workerCap(SiteKey site) {
            return workers;
        }

        @Override
        public boolean allows(Player player, SiteKey site, SettlerAction action) {
            asked.add(action);
            return allowed;
        }

        @Override
        public SettlerLook look(SiteKey site, Settler settler) {
            return new SettlerLook("model", null, "idle", "walk", "work", 1);
        }

        @Override
        public boolean jobRunning(SiteKey site, Settler settler) {
            runningAsked++;
            return running.contains(settler.getId());
        }
    }
}
