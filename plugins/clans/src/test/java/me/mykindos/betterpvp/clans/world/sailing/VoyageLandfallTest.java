package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.TransitTiming;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.longThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("Releasing the staging world once a crew has made landfall")
class VoyageLandfallTest {

    private static final String OCEAN = "sites/ocean/1";

    private final Ocean ocean = mock(Ocean.class);
    private final CrewService crews = mock(CrewService.class);
    private final Sailors sailors = mock(Sailors.class);
    private final VoyageCues cues = mock(VoyageCues.class);
    private final Landfall destination = mock(Landfall.class);
    private final Player sailor = mock(Player.class);
    private final World water = mock(World.class);
    private final World home = mock(World.class);

    /** Runs what the service hands to the main thread. A test swaps it for one that waits. */
    private Executor mainThread = Runnable::run;
    private VoyageService service;
    private Voyage voyage;

    @BeforeEach
    void setUp() {
        when(water.getName()).thenReturn(OCEAN);
        when(home.getName()).thenReturn("world");
        when(sailor.isOnline()).thenReturn(true);
        when(sailor.getWorld()).thenReturn(water);
        when(ocean.release(anyString())).thenReturn(CompletableFuture.completedFuture(null));
        when(sailors.stillIn(any(), anyString())).thenReturn(List.of(sailor));
        when(sailors.turnBack(sailor)).thenReturn(mock(Location.class));
        when(sailors.move(any(), any())).thenReturn(CompletableFuture.completedFuture(true));

        service = new VoyageService(ocean, crews, sailors, cues,
                mock(SiteInstances.class), task -> mainThread.execute(task));
        voyage = new Voyage(new Crew(UUID.randomUUID(), "berth", "world", 4, "veloran"), destination, TransitTiming.DEFAULT,
                OCEAN);
    }

    @Test
    @DisplayName("an arrival that finishes on a network thread is completed on the main thread")
    void anArrivalFinishingOffTheMainThreadIsCompletedOnIt() {
        final Player refused = mock(Player.class);
        when(sailors.stillIn(any(), anyString())).thenReturn(List.of(sailor, refused));
        when(sailors.turnBack(refused)).thenReturn(mock(Location.class));
        final CompletableFuture<List<Player>> ashore = new CompletableFuture<>();
        when(destination.setAshore(any())).thenReturn(ashore);
        final Queue<Runnable> nextTick = new ConcurrentLinkedQueue<>();
        mainThread = nextTick::add;

        service.makeLandfall(voyage);
        CompletableFuture.runAsync(() -> ashore.complete(List.of(refused))).join();
        verifyNoInteractions(cues);
        verify(crews, never()).disband(any());

        while (!nextTick.isEmpty()) {
            nextTick.remove().run();
        }
        verify(cues).landfall(eq(sailor), any());
        verify(cues).noHarbour(refused);
        verify(sailors).move(eq(refused), any());
        verify(crews).disband(voyage.getCrew());
    }

    @Test
    @DisplayName("a crew sent to another server keeps the staging world until the proxy has moved them")
    void aRemoteLandfallWaitsForTheCrewToLeave() {
        when(destination.setAshore(any())).thenReturn(CompletableFuture.completedFuture(List.of()));

        service.makeLandfall(voyage);
        verify(ocean, never()).release(OCEAN);

        when(sailor.isOnline()).thenReturn(false);
        service.releaseEmptied(1_000);
        verify(ocean).release(OCEAN);
    }

    @Test
    @DisplayName("a crew that could not be sent is turned back, and the world goes only once they are out of it")
    void aFailedLandfallTurnsBackBeforeTheWorldGoes() {
        when(destination.setAshore(any())).thenReturn(CompletableFuture.completedFuture(List.of(sailor)));

        service.makeLandfall(voyage);
        verify(sailors).move(any(), any());
        verify(ocean, never()).release(OCEAN);

        when(sailor.getWorld()).thenReturn(home);
        service.releaseEmptied(1_000);
        verify(ocean).release(OCEAN);
    }

    @Test
    @DisplayName("of a crew sent in part, only those left behind are turned back")
    void aPartLandfallTurnsBackOnlyThoseLeftBehind() {
        final Player ashore = mock(Player.class);
        when(ashore.isOnline()).thenReturn(true);
        when(ashore.getWorld()).thenReturn(water);
        when(sailors.stillIn(any(), anyString())).thenReturn(List.of(ashore, sailor));
        when(destination.setAshore(any())).thenReturn(CompletableFuture.completedFuture(List.of(sailor)));

        service.makeLandfall(voyage);

        verify(sailors).move(eq(sailor), any());
        verify(sailors, never()).move(eq(ashore), any());
    }

    @Test
    @DisplayName("a crew that never leaves does not keep the world forever")
    void aStuckCrewDoesNotKeepTheWorldForever() {
        when(destination.setAshore(any())).thenReturn(CompletableFuture.completedFuture(List.of()));
        service.makeLandfall(voyage);

        service.releaseEmptied(System.currentTimeMillis() + 5_000);
        verify(ocean, never()).release(OCEAN);

        service.releaseEmptied(System.currentTimeMillis() + 120_000);
        verify(ocean).release(OCEAN);
    }

    @Test
    @DisplayName("the clock counts on while the destination starts, until the crew has left the staging world")
    void theClockCountsUntilTheCrewIsAshore() {
        final Player mate = mock(Player.class);
        when(mate.isOnline()).thenReturn(true);
        when(mate.getWorld()).thenReturn(water);
        when(sailors.stillIn(any(), anyString())).thenReturn(List.of(sailor, mate));
        final CompletableFuture<List<Player>> ashore = new CompletableFuture<>();
        when(destination.setAshore(any())).thenReturn(ashore);
        voyage.castOff(System.currentTimeMillis() - 45_000);

        service.makeLandfall(voyage);
        service.showVoyageClock();
        verify(cues).clock(eq(sailor), any(), longThat(seconds -> seconds >= 45));
        verify(cues).clock(eq(mate), any(), longThat(seconds -> seconds >= 45));

        // Disbanding leaves only the captain on the roster
        when(sailors.stillIn(any(), anyString())).thenReturn(List.of(sailor));
        ashore.complete(List.of());
        when(sailor.isOnline()).thenReturn(false);
        service.showVoyageClock();
        verify(cues, times(1)).clock(eq(sailor), any(), anyLong());
        verify(cues, times(2)).clock(eq(mate), any(), anyLong());

        when(mate.isOnline()).thenReturn(false);
        service.releaseEmptied(System.currentTimeMillis());
        service.showVoyageClock();
        verify(cues, times(2)).clock(eq(mate), any(), anyLong());
    }
}
