package me.mykindos.betterpvp.clans.world.navigation;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;
import me.mykindos.betterpvp.clans.world.model.Dock;
import me.mykindos.betterpvp.clans.world.sailing.MapPlace;
import me.mykindos.betterpvp.clans.world.sailing.WorldMap;
import me.mykindos.betterpvp.clans.world.ship.crew.Boarding;
import me.mykindos.betterpvp.clans.world.ship.crew.WaitingCrew;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ObjectComponent;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** AC4 and AC5: whose heads stand above a navigator, and to whom. */
class NavigatorsTest {

    private final Boarding boarding = mock(Boarding.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private ServerMock server;
    private PlayerMock viewer;
    private Location stand;
    private Navigators navigators;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final World world = server.addSimpleWorld("dock");
        stand = new Location(world, 0, 64, 0);
        viewer = server.addPlayer("Viewer");
        viewer.teleport(stand.clone().add(5, 0, 0));
        navigators = new Navigators(mock(Clans.class), mock(ClansSceneObjectFactory.class), mock(WorldMap.class), boarding, zones);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private WaitingCrew crew(String berth, boolean clanmate, boolean clouded) {
        final PlayerMock captain = server.addPlayer();
        return new WaitingCrew(new Crew(captain.getUniqueId(), berth, "dock", 4, "veloran"), captain, MapPlace.VELORAN, clanmate, clouded);
    }

    private Component heads() {
        return navigators.heads(viewer, stand, "north");
    }

    private static int[] colour(Component head) {
        assertNotNull(head.color());
        return new int[]{head.color().red(), head.color().green(), head.color().blue()};
    }

    private static void assertMarks(int place, int count, int ring, Component head) {
        final int[] colour = colour(head);
        assertEquals(List.of(5, 7, 5), IntStream.of(colour).mapToObj(channel -> channel & 7).toList(), "the shader's signature");
        assertEquals(List.of(place, count, ring), IntStream.of(colour).mapToObj(channel -> channel >> 3).toList());
    }

    @Test
    void everyCrewOnTheNavigatorsShipHasAHeadInItsRing() {
        final WaitingCrew mate = crew("north", true, false);
        when(boarding.crewsFor(viewer)).thenReturn(List.of(mate, crew("north", false, false),
                crew("south", true, false), crew("north", true, true)));

        final List<Component> heads = heads().children();

        assertEquals(2, heads.size());
        assertMarks(0, 2, 1, heads.getFirst());
        assertMarks(1, 2, 2, heads.getLast());
        final PlayerHeadObjectContents face = (PlayerHeadObjectContents) ((ObjectComponent) heads.getFirst()).contents();
        assertEquals("captain", face.name(), "a name, so the client doesn't look the profile up");
    }

    @Test
    void nobodyWaitingShowsNothing() {
        when(boarding.crewsFor(viewer)).thenReturn(List.of());

        assertNull(heads());
    }

    @Test
    void onlyPlayersOnTheDockOrCloseToTheNavigatorSeeThem() {
        when(boarding.crewsFor(viewer)).thenReturn(List.of(crew("north", true, false)));
        viewer.teleport(stand.clone().add(60, 0, 0));
        assertNull(heads());

        when(zones.hasTagAt(any(), eq(Dock.ZONE_TAG))).thenReturn(true);
        assertNotNull(heads());
    }

    @Test
    void theRowStopsAtTenHeads() {
        when(boarding.crewsFor(viewer)).thenReturn(IntStream.range(0, 12).mapToObj(index -> crew("north", true, false)).toList());

        final List<Component> heads = heads().children();

        assertEquals(10, heads.size());
        assertMarks(9, 10, 1, heads.getLast());
    }
}
