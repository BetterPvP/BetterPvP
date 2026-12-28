package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionHandler;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.ScreenState;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.site.TransitTiming;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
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
import static org.junit.jupiter.api.Assertions.assertNull;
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

/** Which map opens, what each place's card says, and what a click does. */
class WorldMapTest {

    private final GuiScreens gui = mock(GuiScreens.class);
    private final ShipDestinations destinations = mock(ShipDestinations.class);
    private final CampStore camps = mock(CampStore.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final ShipDestination course = mock(ShipDestination.class);
    private final CrewService crews = mock(CrewService.class);
    private final Crew crew = mock(Crew.class);
    private final Holding holding = mock(Holding.class);
    private PluginHarness<Clans, ClansComponent> harness;
    private PlayerMock player;
    private WorldMap map;

    private String screen;
    private ScreenState state;
    private Map<String, ActionHandler> bindings;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        player = harness.join("Captain");
        final Camp camp = mock(Camp.class);
        when(camp.getHolding()).thenReturn(holding);
        when(camps.load(7)).thenReturn(CompletableFuture.completedFuture(camp));
        when(camps.cached(7)).thenReturn(Optional.of(camp));
        when(destinations.campOf(player)).thenReturn(Optional.of(Camps.keyFor(7)));
        when(destinations.standingOn(player)).thenReturn(Optional.of(MapPlace.SPAWN));
        when(destinations.courseTo(eq(player), any())).thenReturn(Optional.of(course));
        when(destinations.courseTo(player, MapPlace.SPAWN)).thenReturn(Optional.empty());
        when(crews.captainedBy(player.getUniqueId())).thenReturn(Optional.of(crew));
        when(destinations.siteOf(player)).thenReturn(Optional.of("spawn"));
        when(course.timingFrom("spawn")).thenReturn(TransitTiming.DEFAULT);
        when(clients.search().online(any(Player.class))).thenReturn(harness.client(player));
        doAnswer(call -> {
            screen = call.getArgument(1);
            state = new ScreenState(call.getArgument(2));
            bindings = call.getArgument(3);
            return null;
        }).when(gui).open(any(Player.class), anyString(), anyMap(), anyMap());
        map = new WorldMap(harness.getPlugin(), gui, destinations, camps, clients, crews);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    private void open() {
        map.open(player);
        harness.tick();
    }

    private ActionResult click(String action, Map<String, Object> args) {
        final ActionResult result = bindings.get(action).handle(new ActionHandler.Context(player, state, args));
        if (result.getKind() == ActionResult.Kind.UPDATE) {
            result.getChange().accept(state);
        }
        return result;
    }

    private void select(MapPlace place) {
        click("select", Map.of("place", place.id()));
    }

    private String text(String key) {
        return PlainTextComponentSerializer.plainText().serialize(state.<Component>get(key, Component.empty()));
    }

    /** AC1 */
    @Test
    void thePaintedMapOpensFirstAndTheSwitchIsRemembered() {
        open();
        assertEquals("clans:map_painted", screen);

        select(MapPlace.VELORAN);
        click("switch", Map.of());
        assertEquals("clans:map_chart", screen);
        assertEquals("veloran", state.get("place"), "the open card stays open");
        assertEquals(Optional.of("chart"), harness.client(player).getProperty(ClientProperty.NAVIGATION_MAP));

        open();
        assertEquals("clans:map_chart", screen);
        click("switch", Map.of());
        assertEquals("clans:map_painted", screen);
    }

    /** AC2 */
    @Test
    void theCloudedTiersNeedAWatchtower() {
        open();
        assertEquals(false, state.get("watchtower"));
        for (MapPlace place : List.of(MapPlace.FAR, MapPlace.OUTER)) {
            select(place);
            assertEquals(false, state.get("open"));
            click("sail", Map.of());
        }
        verify(course, never()).select(player);

        when(holding.hasBuilt(CampStructures.WATCHTOWER)).thenReturn(true);
        open();
        assertEquals(true, state.get("watchtower"));
        select(MapPlace.FAR);
        assertEquals(true, state.get("open"));
        assertEquals(ActionResult.Kind.CLOSE, click("sail", Map.of()).getKind());
        verify(course).select(player);
    }

    /** AC2 */
    @Test
    void aWatchtowerLostWhileTheMapIsOpenStopsTheVoyage() {
        when(holding.hasBuilt(CampStructures.WATCHTOWER)).thenReturn(true);
        open();
        select(MapPlace.OUTER);

        when(holding.hasBuilt(CampStructures.WATCHTOWER)).thenReturn(false);
        click("sail", Map.of());

        verify(course, never()).select(player);
        assertEquals(false, state.get("watchtower"));
        assertEquals(false, state.get("open"));
    }

    @Test
    void aCardSaysHowLongTheCrossingTakesOrWhyThereIsNone() {
        open();
        select(MapPlace.VELORAN);
        assertEquals("Veloran", text("name"));
        assertEquals("10 to 20 seconds at sea", text("note"));

        select(MapPlace.SPAWN);
        assertEquals("You are here", text("note"));
        assertEquals(false, state.get("open"));

        when(destinations.courseTo(player, MapPlace.VELORAN)).thenReturn(Optional.empty());
        select(MapPlace.VELORAN);
        assertEquals("No ship can sail there right now", text("note"));
    }

    @Test
    void choosingAPlaceAgainClosesItsCard() {
        open();
        select(MapPlace.NEAR);
        assertEquals("near", state.get("place"));

        select(MapPlace.NEAR);
        assertEquals("", state.get("place"));
    }

    @Test
    void aPlayerWithoutACampStillGetsTheMap() {
        when(destinations.campOf(player)).thenReturn(Optional.empty());
        when(destinations.courseTo(player, MapPlace.CAMP)).thenReturn(Optional.empty());
        open();
        assertEquals(false, state.get("has_camp"));
        assertEquals(false, state.get("watchtower"));

        select(MapPlace.CAMP);
        assertEquals("Your clan has no camp yet", text("note"));
    }

    @Test
    void aCampRecordThatCannotBeReadStillOpensTheMap() {
        when(camps.load(7)).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("store is down")));

        open();

        assertEquals("clans:map_painted", screen);
    }

    @Test
    void nothingOpensForAPlayerWhoLeftBeforeTheRecordWasRead() {
        final CompletableFuture<Camp> reading = new CompletableFuture<>();
        when(camps.load(7)).thenReturn(reading);
        map.open(player);
        player.disconnect();

        reading.complete(new Camp());
        harness.tick();

        assertNull(screen);
    }

    @Test
    void nothingOpensForAShipThatLeftBeforeTheRecordWasRead() {
        final CompletableFuture<Camp> reading = new CompletableFuture<>();
        when(camps.load(7)).thenReturn(reading);
        map.open(player);
        when(crew.isSailing()).thenReturn(true);

        reading.complete(new Camp());
        harness.tick();

        assertNull(screen);
    }

    /** An island has a crossing time of its own, though the map doesn't show it as a place. */
    @Test
    void theCrossingIsTimedFromTheIslandTheShipIsAt() {
        when(destinations.standingOn(player)).thenReturn(Optional.empty());
        when(destinations.siteOf(player)).thenReturn(Optional.of("mining"));
        when(course.timingFrom("mining")).thenReturn(new TransitTiming(5, 5, 1));
        open();
        select(MapPlace.VELORAN);

        assertTrue(text("note").contains("5"), text("note"));
        assertEquals("", state.get("here"));
    }
}
