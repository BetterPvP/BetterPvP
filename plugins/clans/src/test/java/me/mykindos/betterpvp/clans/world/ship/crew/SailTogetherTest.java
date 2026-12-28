package me.mykindos.betterpvp.clans.world.ship.crew;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.sailing.MapPlace;
import me.mykindos.betterpvp.clans.world.sailing.ShipDestination;
import me.mykindos.betterpvp.clans.world.sailing.ShipDestinations;
import me.mykindos.betterpvp.clans.world.sailing.WorldMap;
import me.mykindos.betterpvp.clans.world.ship.Berth;
import me.mykindos.betterpvp.clans.world.ship.ShipInteractions;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionHandler;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.ScreenState;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.world.site.TransitTiming;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

/** From the click on the navigator to the voyage: taking a ship, joining a friend's, and leaving at the helm. */
class SailTogetherTest {

    private static final String BERTH = "north";

    private final ClanManager clans = mock(ClanManager.class);
    private final ShipDestinations destinations = mock(ShipDestinations.class);
    private final ShipService ships = mock(ShipService.class);
    private final ShipDestination veloran = mock(ShipDestination.class);
    private final Map<Player, ScreenState> screens = new HashMap<>();
    private final Map<Player, Map<String, ActionHandler>> bindings = new HashMap<>();
    private PluginHarness<Clans, ClansComponent> harness;
    private CrewService crews;
    private WorldMap map;
    private ShipInteractions helm;
    private CrewListener listener;
    private Location quay;
    private Location deck;
    private PlayerMock cap;
    private PlayerMock mate;
    private PlayerMock friend;
    private PlayerMock stranger;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        final World dock = harness.getServer().addSimpleWorld("dock");
        quay = new Location(dock, 0, 64, 0);
        deck = new Location(dock, 20, 66, 0);
        cap = join("Cap");
        mate = join("Mate");
        friend = join("Friend");
        stranger = join("Stranger");
        when(clans.isClanMember(any(), any())).thenAnswer(call -> List.of(cap, mate).containsAll(List.of(call.getArguments())));
        when(clans.isAlly(any(), any())).thenAnswer(call -> List.of(cap, friend).containsAll(List.of(call.getArguments())));

        final Berth ship = new Berth(BERTH, "dock", "galleon", deck, deck, new BoundingBox(15, 60, -5, 25, 72, 5), 3);
        when(ships.berth(dock, BERTH)).thenReturn(Optional.of(ship));
        when(ships.berthAt(any())).thenAnswer(call -> Optional.of(ship).filter(berth -> berth.contains(call.getArgument(0))));
        when(destinations.standingOn(any())).thenReturn(Optional.of(MapPlace.SPAWN));
        when(destinations.siteOf(any())).thenReturn(Optional.of("spawn"));
        when(destinations.courseTo(any(), any())).thenReturn(Optional.of(veloran));
        when(destinations.courseTo(any(), eq(MapPlace.SPAWN))).thenReturn(Optional.empty());
        when(veloran.timingFrom(any())).thenReturn(TransitTiming.DEFAULT);

        final GuiScreens gui = mock(GuiScreens.class);
        doAnswer(call -> {
            screens.put(call.getArgument(0), new ScreenState(call.getArgument(2)));
            bindings.put(call.getArgument(0), call.getArgument(3));
            return null;
        }).when(gui).open(any(Player.class), anyString(), anyMap(), anyMap());
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clients.search().online(any(Player.class))).thenAnswer(call -> harness.client(call.getArgument(0)));

        final ConstructorGraph graph = new ConstructorGraph(Map.of(Clans.class, harness.getPlugin(),
                ClanManager.class, clans, ShipDestinations.class, destinations, ShipService.class, ships,
                GuiScreens.class, gui, ClientManager.class, clients, CampStore.class, mock(CampStore.class),
                SceneInteractionRegistry.class, mock(SceneInteractionRegistry.class)));
        crews = graph.get(CrewService.class);
        map = graph.get(WorldMap.class);
        helm = graph.get(ShipInteractions.class);
        listener = graph.get(CrewListener.class);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    private PlayerMock join(String name) {
        final PlayerMock player = harness.join(name);
        player.teleport(quay);
        return player;
    }

    private void click(PlayerMock player, String action, Map<String, Object> args) {
        final ActionResult result = bindings.get(player).get(action).handle(new ActionHandler.Context(player, screens.get(player), args));
        if (result.getKind() == ActionResult.Kind.UPDATE) {
            result.getChange().accept(screens.get(player));
        }
    }

    private void sail(PlayerMock player, MapPlace place) {
        map.open(player, BERTH);
        click(player, "sail", Map.of("place", place.id()));
    }

    private Map<String, Object> pin(PlayerMock player, MapPlace place) {
        map.open(player, BERTH);
        return screens.get(player).<Map<String, Map<String, Object>>>get("pins", Map.of()).get(place.id());
    }

    private void click(PlayerMock player, Map<String, Object> pin) {
        click(player, "crew", Map.of("place", pin.get("place"), "captain", pin.get("captain")));
    }

    private Crew crewOf(PlayerMock player) {
        return crews.crewOf(player.getUniqueId()).orElseThrow();
    }

    private static String text(Object component) {
        return PlainTextComponentSerializer.plainText().serialize((Component) component);
    }

    /** AC1 and AC2 */
    @Test
    void anIslandPutsThePlayerOnDeckAndOnlyTheHelmSails() {
        map.open(cap, BERTH);
        assertNotNull(screens.get(cap));

        click(cap, "sail", Map.of("place", "veloran"));
        assertEquals(deck, cap.getLocation());
        assertTrue(crews.isCaptain(cap.getUniqueId()));
        harness.tick();
        verify(veloran, never()).sail(any());

        helm.takeTheWheel(mate);
        verify(veloran, never()).sail(any());
        helm.takeTheWheel(cap);
        verify(veloran).sail(crewOf(cap));
    }

    /** AC3 and AC5 */
    @Test
    void aClickOnAHeadJoinsThatCrew() {
        sail(cap, MapPlace.VELORAN);

        final Map<String, Object> clan = pin(mate, MapPlace.VELORAN);
        assertEquals("clan", clan.get("ring"));
        assertTrue(text(clan.get("tip")).startsWith("Join Cap"), text(clan.get("tip")));
        assertEquals("ally", pin(friend, MapPlace.VELORAN).get("ring"));
        assertNull(pin(stranger, MapPlace.VELORAN));

        click(mate, clan);
        assertEquals(deck, mate.getLocation());
        assertTrue(crewOf(cap).has(mate.getUniqueId()));
    }

    /** AC5: a stranger can't join, even with a click that names the crew. */
    @Test
    void aStrangersClickJoinsNobody() {
        sail(cap, MapPlace.VELORAN);
        map.open(stranger, BERTH);

        click(stranger, "crew", Map.of("place", "veloran", "captain", cap.getUniqueId().toString()));

        assertEquals(1, crewOf(cap).size());
        assertEquals(quay, stranger.getLocation());
    }

    /** AC3: the crew may have left since the map was drawn. */
    @Test
    void aHeadThatIsGoneByTheClickOnlyRefreshesTheMap() {
        sail(cap, MapPlace.VELORAN);
        final Map<String, Object> head = pin(mate, MapPlace.VELORAN);
        crews.depart(crewOf(cap));

        click(mate, head);

        assertTrue(crews.crewOf(mate.getUniqueId()).isEmpty());
        assertEquals(Map.of(), screens.get(mate).get("pins"));
    }

    /** AC3 */
    @Test
    void severalCrewsShareOneMarkerThatOpens() {
        sail(mate, MapPlace.VELORAN);
        sail(friend, MapPlace.VELORAN);

        final Map<String, Object> marker = pin(cap, MapPlace.VELORAN);
        assertEquals("2", marker.get("count"));
        assertEquals("clan", marker.get("ring"));

        click(cap, marker);
        assertEquals("veloran", screens.get(cap).get("fan"));
        assertEquals(1, screens.get(cap).<Integer>get("fan_rows", 0));
        final List<Map<String, Object>> heads = screens.get(cap).get("fan_crews", List.of());
        assertEquals(List.of("clan", "ally"), heads.stream().map(head -> head.get("ring")).toList());

        click(cap, heads.getLast());
        assertTrue(crewOf(friend).has(cap.getUniqueId()));

        click(cap, marker);
        click(cap, marker);
        assertEquals("", screens.get(cap).get("fan"), "a second click closes it");
    }

    /** AC3 */
    @Test
    void aFullOrCloudedCrewShowsButCannotBeJoined() {
        sail(cap, MapPlace.FAR);
        when(destinations.isClouded(friend, MapPlace.FAR)).thenReturn(true);
        final Map<String, Object> clouded = pin(friend, MapPlace.FAR);
        assertEquals("full", clouded.get("ring"));
        assertTrue(text(clouded.get("tip")).contains("Watchtower"));
        click(friend, clouded);
        assertEquals(1, crewOf(cap).size());

        crews.join(friend.getUniqueId(), crewOf(cap));
        crews.join(stranger.getUniqueId(), crewOf(cap));
        final Map<String, Object> full = pin(mate, MapPlace.FAR);
        assertEquals("full", full.get("ring"));
        click(mate, full);
        assertFalse(crewOf(cap).has(mate.getUniqueId()));
    }

    /** A camp takes in the allies of its clan, so they can come along. */
    @Test
    void anAllyCanJoinACrewBoundForTheCamp() {
        sail(cap, MapPlace.CAMP);

        click(friend, pin(friend, MapPlace.CAMP));

        assertTrue(crewOf(cap).has(friend.getUniqueId()));
    }

    @Test
    void steppingOffTheShipLeavesTheCrew() {
        sail(cap, MapPlace.VELORAN);
        click(mate, pin(mate, MapPlace.VELORAN));

        listener.onMove(new PlayerMoveEvent(mate, deck, deck.clone().add(1, 0, 0)));
        assertTrue(crewOf(cap).has(mate.getUniqueId()));
        listener.onMove(new PlayerMoveEvent(mate, deck, quay));
        assertFalse(crewOf(cap).has(mate.getUniqueId()));

        listener.onMove(new PlayerMoveEvent(cap, deck, quay));
        assertTrue(crews.mustering("dock").isEmpty());
    }

    @Test
    void aNavigatorWithoutAShipBoardsNobody() {
        map.open(cap, BERTH);
        when(ships.berth(any(), anyString())).thenReturn(Optional.empty());

        click(cap, "sail", Map.of("place", "veloran"));

        assertTrue(crews.crewOf(cap.getUniqueId()).isEmpty());
        assertEquals(quay, cap.getLocation());
    }

    /** Picking again changes where the crew goes, and everybody who joined stays. */
    @Test
    void aCaptainWhoPicksAgainKeepsTheCrew() {
        sail(cap, MapPlace.VELORAN);
        click(mate, pin(mate, MapPlace.VELORAN));
        final Crew crew = crewOf(cap);

        sail(cap, MapPlace.NEAR);

        assertEquals(crew, crewOf(mate));
        assertEquals("near", crew.getDestination());
    }

    @Test
    void aMoveThatIsRefusedKeepsThePlayerInTheirCrew() {
        sail(cap, MapPlace.VELORAN);
        sail(friend, MapPlace.VELORAN);
        final Map<String, Object> head = pin(cap, MapPlace.VELORAN);
        harness.getServer().getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onTeleport(PlayerTeleportEvent event) {
                event.setCancelled(true);
            }
        }, harness.getPlugin());

        click(cap, head);

        assertTrue(crews.isCaptain(cap.getUniqueId()));
        assertFalse(crewOf(friend).has(cap.getUniqueId()));
    }

    @Test
    void aVanishedCaptainShowsToNobodyWhoCannotSeeThem() {
        sail(cap, MapPlace.VELORAN);
        mate.hidePlayer(harness.getPlugin(), cap);

        assertNull(pin(mate, MapPlace.VELORAN));
        assertNotNull(pin(friend, MapPlace.VELORAN));
    }

    /** A second ship can't be taken while the first is casting off with the player. */
    @Test
    void aSailingCrewKeepsItsPlayers() {
        sail(cap, MapPlace.VELORAN);
        final Crew crew = crewOf(cap);
        crews.depart(crew);

        sail(cap, MapPlace.NEAR);

        assertEquals(crew, crewOf(cap));
    }
}
