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
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Releasing the staging world once a crew has made landfall")
class VoyageLandfallTest {

    private static final String OCEAN = "sites/ocean/1";

    private final Ocean ocean = mock(Ocean.class);
    private final Sailors sailors = mock(Sailors.class);
    private final Landfall destination = mock(Landfall.class);
    private final Player sailor = mock(Player.class);
    private final World water = mock(World.class);
    private final World home = mock(World.class);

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

        service = new VoyageService(ocean, mock(CrewService.class), sailors, mock(VoyageCues.class),
                mock(SiteInstances.class));
        voyage = new Voyage(new Crew(UUID.randomUUID(), "berth", "world", 4, "veloran"), destination, TransitTiming.DEFAULT,
                OCEAN);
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
}
