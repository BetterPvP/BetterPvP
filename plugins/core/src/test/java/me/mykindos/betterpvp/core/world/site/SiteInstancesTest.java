package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.io.StringReader;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Locating a site for a party")
class SiteInstancesTest {

    private static final String CATALOGUE = """
            hub:
              world:
                clone: "templates/hub"
              lifecycle: POOLED
              max: 2
              capacity: 2
              admission: open
              selection: fill-first
              fallback: overflow
            overflow:
              world:
                adopt: "Overflow"
              lifecycle: PERMANENT
              admission: open
            isle:
              world:
                clone: "templates/isle"
              lifecycle: ON_DEMAND
              role: resource
              min: 1
              admission: party
              dormancy-grace-seconds: 0
            wreck:
              world:
                clone: "templates/wreck"
              lifecycle: ON_DEMAND
              admission: party
              dormancy-grace-seconds: 0
            camp:
              world:
                own: "camps/"
              lifecycle: OWNED
              admission: open
              dormancy: UNLOAD_WHEN_EMPTY
              dormancy-grace-seconds: 0
            solo:
              world:
                clone: "templates/solo"
              lifecycle: POOLED
              max: 1
              admission: open
            """;

    @Mock
    private SiteWorlds worlds;

    @Mock
    private SiteInstanceStore store;

    private SiteRegistry registry;
    private SiteInstances instances;
    private AtomicInteger worldCounter;

    private MockedStatic<Bukkit> bukkitStatic;

    @BeforeEach
    void setUp() {
        bukkitStatic = Mockito.mockStatic(Bukkit.class);
        bukkitStatic.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

        registry = new SiteRegistry(mock(Core.class));
        registry.load(YamlConfiguration.loadConfiguration(new StringReader(CATALOGUE)));
        instances = new SiteInstances(registry, worlds, store, mock(SiteRecovery.class), new SiteOwners(),
                new SiteOpenTimer(() -> null, System::nanoTime), new RoleGate(ServerRole.ALL));
        worldCounter = new AtomicInteger();

        when(worlds.worldNameFor(any(), any(), any())).thenAnswer(call -> {
            final Site site = call.getArgument(0);
            return "worlds/" + site.getId() + "/" + worldCounter.incrementAndGet();
        });
        when(worlds.open(any(), anyString(), any())).thenAnswer(call -> {
            final World world = mock(World.class);
            when(world.getName()).thenReturn(call.getArgument(1));
            return CompletableFuture.completedFuture(world);
        });
        when(worlds.unload(anyString())).thenReturn(CompletableFuture.completedFuture(null));
        when(worlds.destroy(anyString())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @AfterEach
    void tearDown() {
        bukkitStatic.close();
    }

    private SiteInstance locate(String siteId, Party party) {
        return instances.locate(SiteKey.of(siteId), party).join();
    }

    @Test
    @DisplayName("a whole crew is placed together by a single call")
    void crewLandsTogether() {
        final Party crew = Party.of(UUID.randomUUID(), Set.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));

        final SiteInstance instance = locate("wreck", crew);

        assertEquals(4, instance.getOccupants().size(), "everyone in the crew is counted before anybody moves");
        assertTrue(crew.getMembers().containsAll(instance.getOccupants()));
        assertEquals(1, instances.forKey(SiteKey.of("wreck")).size(), "one call makes one instance");
    }

    @Test
    @DisplayName("a stranger never lands in a crew's instance")
    void admissionKeepsStrangersOut() {
        final SiteInstance theirs = locate("wreck", Party.solo(UUID.randomUUID()));
        final SiteInstance mine = locate("wreck", Party.solo(UUID.randomUUID()));

        assertNotEquals(theirs.getId(), mine.getId());
    }

    @Test
    @DisplayName("fill-first packs a pooled site before opening another world")
    void fillFirstPacksBeforeGrowing() {
        final SiteInstance first = locate("hub", Party.solo(UUID.randomUUID()));
        final SiteInstance second = locate("hub", Party.solo(UUID.randomUUID()));

        assertSame(first, second, "the busiest instance with room takes them");
        assertEquals(2, first.getOccupants().size());

        final SiteInstance third = locate("hub", Party.solo(UUID.randomUUID()));
        assertNotEquals(first.getId(), third.getId(), "a full instance sends the next party to a new one");
    }

    @Test
    @DisplayName("a site at its ceiling overflows to its fallback")
    void fullSiteFallsBack() {
        for (int player = 0; player < 4; player++) {
            locate("hub", Party.solo(UUID.randomUUID()));
        }

        assertEquals(2, instances.forKey(SiteKey.of("hub")).size(), "the site stops growing at its maximum");

        final SiteInstance overflowed = locate("hub", Party.solo(UUID.randomUUID()));
        assertEquals("overflow", overflowed.getKey().getSiteId());
    }

    @Test
    @DisplayName("a dormant instance is woken rather than replaced")
    void dormantInstanceIsWoken() {
        final UUID owner = UUID.randomUUID();
        final SiteInstance camp = locate("camp", Party.solo(owner));
        instances.exit(camp, owner);
        instances.sleep(camp.getId()).join();

        assertEquals(SiteInstance.State.DORMANT, camp.getState());

        final SiteInstance returned = locate("camp", Party.solo(owner));

        assertSame(camp, returned);
        assertEquals(SiteInstance.State.READY, returned.getState());
        assertEquals(1, instances.forKey(SiteKey.of("camp")).size());
    }

    @Test
    @DisplayName("an owned site keeps one instance per owner")
    void ownedSitesAreKeyedByOwner() {
        final SiteInstance first = instances.locate(SiteKey.of("camp", 1L), Party.solo(UUID.randomUUID())).join();
        final SiteInstance second = instances.locate(SiteKey.of("camp", 2L), Party.solo(UUID.randomUUID())).join();

        assertNotEquals(first.getId(), second.getId());
        assertEquals(1L, first.getKey().getOwnerId());
        assertEquals(2L, second.getKey().getOwnerId());
    }

    @Test
    @DisplayName("an empty instance is destroyed if its world is disposable and unloaded if it is not")
    void emptyInstancesRetireByPolicy() {
        final UUID sailor = UUID.randomUUID();
        final SiteInstance wreck = locate("wreck", Party.solo(sailor));
        instances.exit(wreck, sailor);

        final UUID clanMember = UUID.randomUUID();
        final SiteInstance camp = instances.locate(SiteKey.of("camp", 3L), Party.solo(clanMember)).join();
        instances.exit(camp, clanMember);

        instances.retireEmptyInstances();

        verify(worlds).destroy(wreck.getWorldName());
        verify(worlds).unload(camp.getWorldName());
        assertEquals(SiteInstance.State.DORMANT, camp.getState());
    }

    @Test
    @DisplayName("an occupied instance is left alone however long it has been up")
    void occupiedInstancesAreNeverRetired() {
        final SiteInstance wreck = locate("wreck", Party.solo(UUID.randomUUID()));

        instances.retireEmptyInstances();

        verify(worlds, never()).destroy(wreck.getWorldName());
        assertEquals(SiteInstance.State.READY, wreck.getState());
    }

    @Test
    @DisplayName("a site holding instances ready keeps them provisioned")
    void warmInstancesAreKeptTopped() {
        instances.refill();

        final List<SiteInstance> warm = instances.forKey(SiteKey.of("isle"));
        assertEquals(1, warm.size(), "the site is topped up to its minimum");
        assertTrue(warm.getFirst().isEmpty(), "a warm instance nobody has claimed has no occupants");

        instances.refill();
        assertEquals(1, instances.forKey(SiteKey.of("isle")).size(), "a second pass does not double up");
    }

    @Test
    @DisplayName("only servers of a site's own role keep it ready, and others still open it for a party")
    void onlyTheSitesRoleKeepsItReady() {
        final SiteKey isle = SiteKey.of("isle");
        final SiteInstances campServer = onRole(ServerRole.CAMP);
        final SiteInstances resourceServer = onRole(ServerRole.RESOURCE);

        campServer.refill();
        resourceServer.refill();

        assertTrue(campServer.forKey(isle).isEmpty());
        assertEquals(1, resourceServer.forKey(isle).size());

        final UUID visitor = UUID.randomUUID();
        final SiteInstance opened = campServer.locate(isle, Party.solo(visitor)).join();
        campServer.exit(opened, visitor);
        campServer.retireEmptyInstances();
        resourceServer.retireEmptyInstances();

        assertTrue(campServer.forKey(isle).isEmpty(), "nothing holds it ready here once it is empty");
        assertEquals(1, resourceServer.forKey(isle).size());
    }

    private SiteInstances onRole(ServerRole role) {
        return new SiteInstances(registry, worlds, store, mock(SiteRecovery.class), new SiteOwners(),
                new SiteOpenTimer(() -> null, System::nanoTime), new RoleGate(role));
    }

    @Test
    @DisplayName("a party claims the warm instance instead of waiting on a new world")
    void warmInstanceIsClaimedFirst() {
        instances.refill();
        final SiteInstance warm = instances.forKey(SiteKey.of("isle")).getFirst();

        final SiteInstance located = locate("isle", Party.solo(UUID.randomUUID()));

        assertSame(warm, located);
        verify(worlds, times(1)).open(any(), anyString(), any());
    }

    @Test
    @DisplayName("an instance with occupants refuses to be released without force")
    void releaseRefusesWhileOccupied() {
        final SiteInstance wreck = locate("wreck", Party.solo(UUID.randomUUID()));

        instances.release(wreck.getId()).join();
        verify(worlds, never()).destroy(wreck.getWorldName());
        assertTrue(instances.find(wreck.getId()).isPresent());

        instances.release(wreck.getId(), true).join();
        verify(worlds).destroy(wreck.getWorldName());
        assertFalse(instances.find(wreck.getId()).isPresent());
    }

    @Test
    @DisplayName("a second party asking while the instance opens waits for that instance")
    void aSecondLocateWhileOpeningReusesTheInstance() {
        final CompletableFuture<World> opening = new CompletableFuture<>();
        when(worlds.open(any(), anyString(), any())).thenReturn(opening);
        final SiteKey key = SiteKey.of("camp", 7L);
        final UUID first = UUID.randomUUID();
        final UUID second = UUID.randomUUID();

        final CompletableFuture<SiteInstance> a = instances.locate(key, Party.solo(first));
        final CompletableFuture<SiteInstance> b = instances.locate(key, Party.solo(second));
        assertEquals(1, instances.forKey(key).size());

        opening.complete(mock(World.class));
        assertSame(a.join(), b.join());
        assertEquals(Set.of(first, second), a.join().getOccupants());
        verify(worlds, times(1)).open(any(), anyString(), any());
    }

    @Test
    @DisplayName("two threads asking at once for a site of one never get two instances")
    void concurrentLocatesForASiteOfOneGiveOneInstance() throws Exception {
        // The first caller is slow between counting the instances and registering its own
        Mockito.doAnswer(call -> {
            Thread.sleep(200);
            return "worlds/solo/" + worldCounter.incrementAndGet();
        }).when(worlds).worldNameFor(any(), any(), any());
        final ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            final Future<SiteInstance> a = pool.submit(() -> instances.locate(SiteKey.of("solo"), Party.solo(UUID.randomUUID())).join());
            final Future<SiteInstance> b = pool.submit(() -> instances.locate(SiteKey.of("solo"), Party.solo(UUID.randomUUID())).join());
            assertSame(a.get(), b.get());
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, instances.forKey(SiteKey.of("solo")).size());
    }

    @Test
    @DisplayName("a camp that cannot be put to sleep stays ready, and the next party gets it")
    void aSleepThatFailsLeavesTheInstanceReady() {
        final UUID owner = UUID.randomUUID();
        final SiteInstance camp = locate("camp", Party.solo(owner));
        instances.exit(camp, owner);
        when(worlds.unload(camp.getWorldName())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("still loaded")));

        instances.sleep(camp.getId()).exceptionally(ignored -> null).join();

        assertEquals(SiteInstance.State.READY, camp.getState());
        assertSame(camp, locate("camp", Party.solo(owner)));
        assertEquals(1, instances.forKey(SiteKey.of("camp")).size());
    }

    @Test
    @DisplayName("on server start the survivors of the last run are taken back and the warm sites are topped up")
    void serverStartRecoversSurvivorsThenRefills() {
        final SiteRecovery recovery = mock(SiteRecovery.class);
        final SiteInstance survivor = new SiteInstance(UUID.randomUUID(), SiteKey.of("camp", 9L), "worlds/camp/old",
                SiteInstance.State.DORMANT);
        when(recovery.recover()).thenReturn(CompletableFuture.completedFuture(List.of(survivor)));
        final SiteInstances recovering = new SiteInstances(registry, worlds, store, recovery, new SiteOwners(),
                new SiteOpenTimer(() -> null, System::nanoTime), new RoleGate(ServerRole.ALL));
        assertFalse(recovering.whenRecovered().isDone());

        recovering.onServerStart(new ServerStartEvent());

        assertTrue(recovering.whenRecovered().isDone());
        assertSame(survivor, recovering.find(survivor.getId()).orElseThrow());
        assertEquals(1, recovering.forKey(SiteKey.of("isle")).size(), "recovery is followed by a refill");
    }

    @Test
    @DisplayName("a failed recovery still lets startup carry on")
    void failedRecoveryStillCompletes() {
        final SiteRecovery recovery = mock(SiteRecovery.class);
        when(recovery.recover()).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("no database")));
        final SiteInstances recovering = new SiteInstances(registry, worlds, store, recovery, new SiteOwners(),
                new SiteOpenTimer(() -> null, System::nanoTime), new RoleGate(ServerRole.ALL));

        recovering.onServerStart(new ServerStartEvent());

        assertTrue(recovering.whenRecovered().isDone());
        assertFalse(recovering.whenRecovered().isCompletedExceptionally());
        assertEquals(1, recovering.forKey(SiteKey.of("isle")).size());
    }

    @Test
    @DisplayName("lookups find an instance by id, world, occupant, site and id prefix")
    void lookups() {
        final UUID sailor = UUID.randomUUID();
        final SiteInstance wreck = locate("wreck", Party.solo(sailor));

        assertSame(wreck, instances.find(wreck.getId()).orElseThrow());
        assertSame(wreck, instances.byWorld(wreck.getWorldName()).orElseThrow());
        assertSame(wreck, instances.byOccupant(sailor).orElseThrow());
        assertEquals(List.of(wreck), instances.forKey(SiteKey.of("wreck")));
        assertEquals(List.of(wreck), instances.matchIdPrefix(wreck.getId().toString().substring(0, 6).toUpperCase()));
        assertTrue(instances.all().contains(wreck));
        assertTrue(instances.byWorld("nowhere").isEmpty());
    }

    @Test
    @DisplayName("entering, exiting and abandoning change who an instance counts")
    void enterExitAndAbandon() {
        final UUID sailor = UUID.randomUUID();
        final UUID friend = UUID.randomUUID();
        final Party crew = Party.of(sailor, Set.of(friend));
        final SiteInstance wreck = locate("wreck", crew);

        instances.exit(wreck, friend);
        assertEquals(Set.of(sailor), wreck.getOccupants());

        instances.enter(wreck, friend);
        assertEquals(Set.of(sailor, friend), wreck.getOccupants());

        instances.abandon(wreck, crew);
        assertTrue(wreck.isEmpty());
        assertTrue(instances.byOccupant(sailor).isEmpty());
    }

    @Test
    @DisplayName("sleeping unloads the world and records the instance as dormant")
    void sleepUnloadsAndRecordsDormant() {
        final UUID owner = UUID.randomUUID();
        final SiteInstance camp = locate("camp", Party.solo(owner));
        instances.exit(camp, owner);

        instances.sleep(camp.getId()).join();

        verify(worlds).unload(camp.getWorldName());
        verify(store).updateState(camp.getId(), SiteInstance.State.DORMANT);
        assertEquals(SiteInstance.State.DORMANT, camp.getState());
        assertTrue(instances.find(camp.getId()).isPresent(), "a dormant instance stays known here");
    }

    @Test
    @DisplayName("sleeping an instance that is not ready, or not known, does nothing")
    void sleepIgnoresInstancesThatAreNotReady() {
        final UUID owner = UUID.randomUUID();
        final SiteInstance camp = locate("camp", Party.solo(owner));
        instances.exit(camp, owner);
        instances.sleep(camp.getId()).join();

        instances.sleep(camp.getId()).join();
        instances.sleep(UUID.randomUUID()).join();

        verify(worlds, times(1)).unload(anyString());
    }

    @Test
    @DisplayName("handing off closes the world and forgets the instance once its record is saved")
    void handOffForgetsTheInstance() {
        final SiteInstance camp = locate("camp", Party.solo(UUID.randomUUID()));

        instances.handOff(camp.getId()).join();

        verify(worlds).unload(camp.getWorldName());
        verify(worlds, never()).destroy(anyString());
        verify(store).delete(camp.getId());
        assertTrue(instances.find(camp.getId()).isEmpty());
    }

    @Test
    @DisplayName("a hand-off whose record was not saved keeps the instance here, dormant")
    void handOffWithAFailedSaveStaysDormant() {
        final PluginManager plugins = mock(PluginManager.class);
        bukkitStatic.when(Bukkit::getPluginManager).thenReturn(plugins);
        doAnswer(call -> {
            if (call.getArgument(0) instanceof SiteInstanceHandoffEvent event) {
                event.waitFor(CompletableFuture.failedFuture(new IllegalStateException("database down")));
            }
            return null;
        }).when(plugins).callEvent(any());
        final SiteInstance camp = locate("camp", Party.solo(UUID.randomUUID()));

        assertThrows(CompletionException.class, () -> instances.handOff(camp.getId()).join());

        assertSame(camp, instances.find(camp.getId()).orElseThrow());
        assertEquals(SiteInstance.State.DORMANT, camp.getState());
        verify(store).updateState(camp.getId(), SiteInstance.State.DORMANT);
        verify(store, never()).delete(camp.getId());
    }

    @Test
    @DisplayName("a release whose world cannot be destroyed leaves the instance as it was")
    void aFailedReleaseRestoresTheInstance() {
        final UUID sailor = UUID.randomUUID();
        final SiteInstance wreck = locate("wreck", Party.solo(sailor));
        instances.exit(wreck, sailor);
        when(worlds.destroy(wreck.getWorldName())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("locked")));

        assertThrows(CompletionException.class, () -> instances.release(wreck.getId()).join());

        assertEquals(SiteInstance.State.READY, wreck.getState());
        assertTrue(instances.find(wreck.getId()).isPresent());
        verify(store, never()).delete(wreck.getId());
    }

    @Test
    @DisplayName("a world that fails to open is not left behind as an instance")
    void aFailedProvisionIsForgotten() {
        when(worlds.open(any(), anyString(), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("no template")));

        assertThrows(CompletionException.class, () -> locate("wreck", Party.solo(UUID.randomUUID())));

        assertTrue(instances.forKey(SiteKey.of("wreck")).isEmpty());
        verify(store, never()).save(any());
    }

    @Test
    @DisplayName("a dormant instance that fails to wake stays dormant")
    void aFailedWakeStaysDormant() {
        final UUID owner = UUID.randomUUID();
        final SiteInstance camp = locate("camp", Party.solo(owner));
        instances.exit(camp, owner);
        instances.sleep(camp.getId()).join();
        when(worlds.open(any(), anyString(), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("corrupt")));

        assertThrows(CompletionException.class, () -> locate("camp", Party.solo(owner)));

        assertEquals(SiteInstance.State.DORMANT, camp.getState());
        assertEquals(1, instances.forKey(SiteKey.of("camp")).size());
        assertTrue(camp.isEmpty(), "the party is no longer reserved on a world it never reached");
        assertTrue(instances.byOccupant(owner).isEmpty());
    }

    @Test
    @DisplayName("a party that joined a wake in progress is released when that wake fails")
    void aFailedWakeReleasesEveryPartyWaitingOnIt() {
        final UUID owner = UUID.randomUUID();
        final UUID friend = UUID.randomUUID();
        final SiteKey key = SiteKey.of("camp", 11L);
        final SiteInstance camp = instances.locate(key, Party.solo(owner)).join();
        instances.exit(camp, owner);
        instances.sleep(camp.getId()).join();
        final CompletableFuture<World> opening = new CompletableFuture<>();
        when(worlds.open(any(), anyString(), any())).thenReturn(opening);

        final CompletableFuture<SiteInstance> waking = instances.locate(key, Party.solo(owner));
        final CompletableFuture<SiteInstance> joined = instances.locate(key, Party.solo(friend));
        assertEquals(Set.of(owner, friend), camp.getOccupants());

        opening.completeExceptionally(new IllegalStateException("corrupt"));

        assertThrows(CompletionException.class, waking::join);
        assertThrows(CompletionException.class, joined::join);
        assertEquals(SiteInstance.State.DORMANT, camp.getState());
        assertTrue(camp.isEmpty(), "neither party stays reserved on the camp");
    }

    @Test
    @DisplayName("a provisioned instance is saved once it is ready")
    void aProvisionedInstanceIsSaved() {
        final SiteInstance wreck = locate("wreck", Party.solo(UUID.randomUUID()));

        assertEquals(SiteInstance.State.READY, wreck.getState());
        verify(store).save(wreck);
    }

    @Test
    @DisplayName("an unknown site refuses the party")
    void unknownSiteRefuses() {
        assertThrows(CompletionException.class, () -> locate("nowhere", Party.solo(UUID.randomUUID())));
    }

    @Test
    @DisplayName("a site with no capacity set takes every party into its one instance")
    void noCapacityMeansNoLimit() {
        final SiteInstance first = locate("solo", Party.solo(UUID.randomUUID()));
        final SiteInstance second = locate("solo", Party.solo(UUID.randomUUID()));

        assertSame(first, second);
        assertEquals(2, first.getOccupants().size());
    }
}
