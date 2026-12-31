package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.ship.crew.Boarding;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionHandler;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.ScreenState;
import me.mykindos.betterpvp.core.world.site.TransitTiming;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Which map opens, what each place says, and what a click does. */
class WorldMapTest {

    private static final String BERTH = "north";

    private final GuiScreens gui = mock(GuiScreens.class);
    private final ShipDestinations destinations = mock(ShipDestinations.class);
    private final CampStore camps = mock(CampStore.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final ShipDestination course = mock(ShipDestination.class);
    private final Boarding boarding = mock(Boarding.class);
    private PluginHarness<Clans, ClansComponent> harness;
    private PlayerMock player;
    private WorldMap map;

    private String screen;
    private ScreenState state;
    private int opened;
    private Map<String, ActionHandler> bindings;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        player = harness.join("Captain");
        when(camps.load(7)).thenReturn(CompletableFuture.completedFuture(new Camp()));
        when(destinations.campOf(player)).thenReturn(Optional.of(Camps.keyFor(7)));
        when(destinations.standingOn(player)).thenReturn(Optional.of(MapPlace.SPAWN));
        when(destinations.courseTo(eq(player), any())).thenReturn(Optional.of(course));
        when(destinations.courseTo(player, MapPlace.SPAWN)).thenReturn(Optional.empty());
        when(destinations.siteOf(player)).thenReturn(Optional.of("spawn"));
        when(course.timingFrom("spawn")).thenReturn(TransitTiming.DEFAULT);
        when(clients.search().online(any(Player.class))).thenReturn(harness.client(player));
        doAnswer(call -> {
            screen = call.getArgument(1);
            state = new ScreenState(call.getArgument(2));
            bindings = call.getArgument(3);
            opened++;
            return null;
        }).when(gui).open(any(Player.class), anyString(), anyMap(), anyMap());
        when(gui.state(player)).thenAnswer(call -> state);
        map = new WorldMap(harness.getPlugin(), gui, destinations, camps, clients, boarding);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    private void open() {
        map.open(player, BERTH);
        harness.tick();
    }

    private ActionResult click(String action, Map<String, Object> args) {
        final ActionResult result = bindings.get(action).handle(new ActionHandler.Context(player, state, args));
        if (result.getKind() == ActionResult.Kind.UPDATE) {
            result.getChange().accept(state);
        }
        return result;
    }

    private String tip(MapPlace place) {
        return PlainTextComponentSerializer.plainText().serialize(state.<Map<String, Component>>get("tips", Map.of()).get(place.id()));
    }

    /** AC1 */
    @Test
    void thePaintedMapOpensFirstAndTheSwitchIsRemembered() {
        open();
        assertEquals("clans:map_painted", screen);

        click("switch", Map.of());
        assertEquals("clans:map_chart", screen);
        assertEquals(Optional.of("chart"), harness.client(player).getProperty(ClientProperty.NAVIGATION_MAP));

        open();
        assertEquals("clans:map_chart", screen);
        click("switch", Map.of());
        assertEquals("clans:map_painted", screen);
    }

    /** AC1: the map doesn't wait for the camp's record, and draws the clouds again only when the record changes them. */
    @Test
    void theMapOpensAtOnceAndFollowsTheRecord() {
        final CompletableFuture<Camp> reading = new CompletableFuture<>();
        when(camps.load(7)).thenReturn(reading);
        map.open(player, BERTH);
        assertEquals("clans:map_painted", screen);
        assertEquals(false, state.get("watchtower"));

        when(destinations.hasWatchtower(player)).thenReturn(true);
        reading.complete(new Camp());
        harness.tick();
        assertEquals(true, state.get("watchtower"));

        assertEquals(2, opened);
        open();
        assertEquals(3, opened, "nothing changed, so it isn't drawn a second time");
    }

    @Test
    void aMapThatWasClosedStaysClosed() {
        final CompletableFuture<Camp> reading = new CompletableFuture<>();
        when(camps.load(7)).thenReturn(reading);
        map.open(player, BERTH);
        when(gui.state(player)).thenReturn(null);

        when(destinations.hasWatchtower(player)).thenReturn(true);
        reading.complete(new Camp());
        harness.tick();

        assertEquals(1, opened);
    }

    @Test
    void aCampRecordThatCannotBeReadStillOpensTheMap() {
        when(camps.load(7)).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("store is down")));

        open();

        assertEquals("clans:map_painted", screen);
        assertEquals(1, opened);
    }

    /** AC2 */
    @Test
    void aPlaceThatCannotBeReachedAnyMoreBoardsNobody() {
        open();
        when(destinations.courseTo(player, MapPlace.OUTER)).thenReturn(Optional.empty());

        assertEquals(ActionResult.Kind.UPDATE, click("sail", Map.of("place", "outer")).getKind());
        verify(boarding, never()).takeShip(any(), any(), any());

        assertEquals(ActionResult.Kind.CLOSE, click("sail", Map.of("place", "near")).getKind());
        verify(boarding).takeShip(player, BERTH, MapPlace.NEAR);
    }

    @Test
    void aPlaceSaysHowLongTheCrossingTakesOrWhyThereIsNone() {
        when(destinations.courseTo(player, MapPlace.NEAR)).thenReturn(Optional.empty());
        open();

        assertEquals("Veloran\nOn your own ship\n10 to 20 seconds at sea", tip(MapPlace.VELORAN));
        assertEquals("Spawn\nYou are here", tip(MapPlace.SPAWN));
        assertEquals("Near Isles\nNo ship can sail there right now", tip(MapPlace.NEAR));
    }

    @Test
    void aPlayerWithoutACampStillGetsTheMap() {
        when(destinations.campOf(player)).thenReturn(Optional.empty());
        when(destinations.courseTo(player, MapPlace.CAMP)).thenReturn(Optional.empty());
        open();
        assertEquals(false, state.get("has_camp"));
        assertEquals("Camps\nYour clan has no camp yet", tip(MapPlace.CAMP));
    }

    /** An island has a crossing time of its own, though the map doesn't show it as a place. */
    @Test
    void theCrossingIsTimedFromTheIslandTheShipIsAt() {
        when(destinations.standingOn(player)).thenReturn(Optional.empty());
        when(destinations.siteOf(player)).thenReturn(Optional.of("mining"));
        when(course.timingFrom("mining")).thenReturn(new TransitTiming(5, 5, 1));
        open();

        assertTrue(tip(MapPlace.VELORAN).endsWith("\n5 seconds at sea"), tip(MapPlace.VELORAN));
        assertEquals("", state.get("here"));
    }

    @Test
    void staffWithoutAShipGoStraightToAnyPlace() {
        when(destinations.staffCourseTo(player, MapPlace.OUTER)).thenReturn(Optional.of(course));
        when(course.displayName()).thenReturn(Component.text("Outer Isles"));
        when(course.setAshore(List.of(player))).thenReturn(CompletableFuture.completedFuture(List.of()));
        map.openForStaff(player, null);

        assertEquals(true, state.get("watchtower"), "no clouds");
        assertEquals("Outer Isles\nStraight there, without a ship", tip(MapPlace.OUTER));
        assertEquals(ActionResult.Kind.CLOSE, click("sail", Map.of("place", "outer")).getKind());
        verify(course).setAshore(List.of(player));
        verify(boarding, never()).takeShip(any(), any(), any());
    }

    @Test
    void staffWithAShipBoardItWhereItCanSailAndGoStraightToTheRest() {
        when(destinations.courseTo(player, MapPlace.OUTER)).thenReturn(Optional.empty());
        when(destinations.staffCourseTo(eq(player), any())).thenReturn(Optional.of(course));
        when(course.displayName()).thenReturn(Component.text("Outer Isles"));
        when(course.setAshore(List.of(player))).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("no room")));
        map.openForStaff(player, BERTH);

        click("sail", Map.of("place", "near"));
        verify(boarding).takeShip(player, BERTH, MapPlace.NEAR);
        verify(course, never()).setAshore(any());

        click("sail", Map.of("place", "outer"));
        harness.tick();
        assertEquals("Travel> Taking you to Outer Isles.", said());
        assertEquals("Travel> That destination is not available right now.", said());
    }

    private String said() {
        return PlainTextComponentSerializer.plainText().serialize(Translations.render(player.nextComponentMessage(), player.locale()));
    }
}
