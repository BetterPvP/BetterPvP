package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.clans.world.ship.Berth;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.TransitTiming;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Setting sail")
class VoyageDepartureTest {

    private static final String OCEAN = "sites/ocean/1";
    private static final TransitTiming FROM_SPAWN = new TransitTiming(5, 5, 0.25);

    private final Ocean ocean = mock(Ocean.class);
    private final Sailors sailors = mock(Sailors.class);
    private final Landfall destination = mock(Landfall.class);
    private final SiteInstances instances = mock(SiteInstances.class);
    private final World water = mock(World.class);
    private final CompletableFuture<Boolean> boarding = new CompletableFuture<>();
    private final Crew crew = new Crew(UUID.randomUUID(), "berth", "spawn", 4, "veloran");

    private CrewService crews;
    private VoyageService service;

    @BeforeEach
    void setUp() {
        final Berth berth = new Berth("berth", OCEAN, "galleon", mock(Location.class), mock(Location.class), null, 4);
        when(water.getName()).thenReturn(OCEAN);
        when(ocean.claim()).thenReturn(CompletableFuture.completedFuture(water));
        when(ocean.moor(water, crew)).thenReturn(Optional.of(berth));
        when(sailors.aboard(crew)).thenReturn(List.of(mock(Player.class)));
        when(sailors.move(any(), any())).thenReturn(boarding);
        when(instances.byWorld(anyString())).thenReturn(Optional.empty());
        when(destination.timingFrom(any())).thenReturn(TransitTiming.DEFAULT);
        when(destination.timingFrom("spawn")).thenReturn(FROM_SPAWN);

        crews = mock(CrewService.class);
        service = new VoyageService(ocean, crews, sailors, mock(VoyageCues.class), instances,
                Runnable::run);
    }

    private Voyage begin() {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getWorld(OCEAN)).thenReturn(water);
            assertTrue(service.begin(crew, destination).join());
        }
        return service.voyageOf(crew.getCaptain()).orElseThrow();
    }

    @Test
    @DisplayName("a voyage takes as long as the crossing from the site the ship left")
    void timedFromTheSiteDeparted() {
        when(instances.byWorld("spawn")).thenReturn(Optional.of(new SiteInstance(UUID.randomUUID(),
                SiteKey.of("spawn"), "spawn", SiteInstance.State.READY)));

        assertEquals(FROM_SPAWN, begin().getTiming());
    }

    @Test
    @DisplayName("a ship moored outside any site takes the destination's usual time")
    void timedFromNowhere() {
        assertEquals(TransitTiming.DEFAULT, begin().getTiming());
    }

    @Test
    @DisplayName("the crossing does not begin until the crew is aboard")
    void waitsForTheCrew() {
        final Voyage voyage = begin();
        final long muchLater = System.currentTimeMillis() + 60_000;
        assertFalse(voyage.arrives(muchLater, 0.0), "somebody is still being moved onto the ship");
        assertEquals(0, voyage.elapsedSeconds(muchLater));

        boarding.complete(true);
        assertFalse(voyage.arrives(System.currentTimeMillis(), 0.0));
        assertTrue(voyage.arrives(muchLater, 0.0));
    }

    @Test
    @DisplayName("a teleport that fails does not hold the rest of the crew at sea")
    void sailsWithoutAFailedTeleport() {
        final Voyage voyage = begin();
        boarding.completeExceptionally(new IllegalStateException("refused"));

        assertTrue(voyage.arrives(System.currentTimeMillis() + 60_000, 0.0));
    }

    @Test
    @DisplayName("a crew counts as sailing while its staging world is still being made")
    void sailsFromTheClick() {
        when(ocean.claim()).thenReturn(new CompletableFuture<>());
        service.begin(crew, destination);

        verify(crews).depart(crew);
    }

    @Test
    @DisplayName("the destination starts getting ready at the click, once, even if the captain clicks again")
    void preparesTheDestinationAsTheCrewLeaves() {
        when(ocean.claim()).thenReturn(new CompletableFuture<>());
        service.begin(crew, destination);
        service.begin(crew, destination);

        verify(destination).prepare();
        verify(destination, never()).setAshore(any());
    }

    @Test
    @DisplayName("a crew without a staging world is released, so its captain can gather a new one")
    void releasedWithoutAWorld() {
        when(ocean.claim()).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("no world")));

        assertFalse(service.begin(crew, destination).join());
        verify(crews).disband(crew);
    }

    @Test
    @DisplayName("arrival is rolled often enough for a five second crossing to end on time")
    void rollsEverySecond() throws Exception {
        final UpdateEvent schedule = VoyageService.class.getMethod("rollForLandfall").getAnnotation(UpdateEvent.class);
        assertTrue(schedule.delay() <= 1000);
    }
}
