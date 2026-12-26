package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import dev.brauw.golem.api.Forma;
import dev.brauw.golem.format.Animation;
import dev.brauw.golem.format.Model;
import dev.brauw.mapper.export.JsonExportStrategy;
import dev.brauw.mapper.region.CuboidRegion;
import dev.brauw.mapper.region.PathRegion;
import dev.brauw.mapper.region.PerspectiveRegion;
import dev.brauw.mapper.region.PointRegion;
import dev.brauw.mapper.region.PolygonRegion;
import dev.brauw.mapper.region.Region;
import dev.brauw.mapper.region.RegionColor;
import dev.brauw.mapper.region.RegionOptions;
import dev.brauw.mapper.session.event.RegionsSavedEvent;
import io.papermc.paper.entity.TeleportFlag;
import io.papermc.paper.event.player.PlayerFailMoveEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.AimModel;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.Center;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.DatapointAnswer;
import me.mykindos.betterpvp.buildmod.protocol.DatapointChanged;
import me.mykindos.betterpvp.buildmod.protocol.DatapointRemoved;
import me.mykindos.betterpvp.buildmod.protocol.DatapointTypeList;
import me.mykindos.betterpvp.buildmod.protocol.Datapoints;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.FindAnimations;
import me.mykindos.betterpvp.buildmod.protocol.FindChoices;
import me.mykindos.betterpvp.buildmod.protocol.FindDatapoints;
import me.mykindos.betterpvp.buildmod.protocol.GoTo;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.ModelAnimations;
import me.mykindos.betterpvp.buildmod.protocol.Noclip;
import me.mykindos.betterpvp.buildmod.protocol.PutDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.RemoveDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.TurnIntoModels;
import me.mykindos.betterpvp.datapoint.Shape;
import me.mykindos.betterpvp.placedmodel.PlacedModel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Marker;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

@DisplayName("Datapoints that builders place with the mod")
class DatapointsTest {

    @TempDir
    private Path store;
    @TempDir
    private Path assets;
    @TempDir
    private Path worlds;
    private ServerMock server;
    private BuildServerPlugin plugin;
    private final List<Object> toMira = new ArrayList<>();
    private final List<Object> toTheo = new ArrayList<>();
    private PlayerMock mira;
    private PlayerMock theo;

    private FolderAssets published;

    @BeforeEach
    void boot() throws IOException {
        published = new FolderAssets(assets);
        Files.createFile(published.publish("ship1", AssetVersion.STRUCTURE, null).resolve("ship1.structure"));
        Files.createFile(published.publish("camps/barracks", AssetVersion.STRUCTURE, null).resolve("barracks_2.structure"));
        Files.createFile(published.publish("npcs", AssetVersion.MODEL, null).resolve("Skin_Farmer.bbmodel"));
        Files.write(published.publish("spawn", "castle").resolve("level.dat"), Worlds.level(1));
        server = MockBukkit.mock(new ServerMock() {
            @Override
            public World createWorld(WorldCreator creator) {
                final World world = new BuildsTest.SavedWorld(creator, worlds.resolve(creator.key().getKey()));
                addWorld((WorldMock) world);
                return world;
            }
        });
        plugin = BuildsTest.StoredPlugin.load(new FolderStore(store), published);
        mira = join("Mira", toMira);
        theo = join("Theo", toTheo);
        mira.addAttachment(plugin, Builders.PERMISSION, true);
        theo.addAttachment(plugin, Builders.PERMISSION, true);
        say(mira, new EnterBuild("castle"));
        assertEquals("castle", BuildNames.of(mira.getWorld()).orElseThrow());
        theo.teleport(mira.getLocation());
        toMira.clear();
        toTheo.clear();
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    private PlayerMock join(String name, List<Object> sent) {
        final PlayerMock player = new PlayerMock(server, name) {
            @Override
            public void sendPluginMessage(Plugin source, String channel, byte[] message) {
                sent.add(BuildModCodec.decode(message).orElseThrow());
            }

            @Override
            public CompletableFuture<Boolean> teleportAsync(Location location, PlayerTeleportEvent.TeleportCause cause, TeleportFlag... flags) {
                return CompletableFuture.completedFuture(teleport(location, cause));
            }
        };
        server.addPlayer(player);
        return player;
    }

    private void say(PlayerMock player, Object message) {
        server.getMessenger().dispatchIncomingMessage(player, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
        server.getScheduler().performTicks(10);
    }

    private DatapointAnswer put(Datapoint datapoint) {
        toMira.clear();
        say(mira, new PutDatapoint(7, datapoint));
        return last(toMira, DatapointAnswer.class);
    }

    /** Places one, and answers how it was saved. */
    private Datapoint place(Datapoint datapoint) {
        assertEquals(new DatapointAnswer(7, null, null), put(datapoint));
        return last(toMira, DatapointChanged.class).getDatapoint();
    }

    private static <T> T last(List<Object> sent, Class<T> type) {
        return sent.stream().filter(type::isInstance).map(type::cast).reduce((one, other) -> other).orElseThrow();
    }

    private static Datapoint datapoint(String type, Shape shape, Map<String, String> properties, double... coordinates) {
        final List<Datapoint.Position> positions = new ArrayList<>();
        for (int i = 0; i < coordinates.length; i += 3) {
            positions.add(new Datapoint.Position(coordinates[i], coordinates[i + 1], coordinates[i + 2]));
        }
        return new Datapoint(null, type, null, shape, positions, shape == Shape.PERSPECTIVE ? 90 : 0, 0, properties);
    }

    private static Datapoint berth(String id) {
        return datapoint("ship_berth", Shape.PERSPECTIVE, Map.of("id", id), -3.5, 64, 2.5);
    }

    private static Datapoint named(String name) {
        return new Datapoint(null, null, name, Shape.POINT, List.of(new Datapoint.Position(1, 2, 3)), 0, 0, Map.of("mood", "calm"));
    }

    private static Datapoint with(Datapoint old, Map<String, String> properties) {
        return new Datapoint(old.getId(), old.getType(), old.getName(), old.getShape(), old.getPositions(), old.getYaw(), old.getPitch(), properties);
    }

    private Path file() {
        return mira.getWorld().getWorldPath().resolve("dataPoints.json");
    }

    @Test
    @DisplayName("reach the file that the game reads, and everyone in the build")
    void placed() {
        final Datapoint berth = place(berth("north"));
        assertEquals("ship_berth", berth.getName());
        assertEquals(new DatapointChanged(berth), toTheo.getLast());

        final PerspectiveRegion saved = (PerspectiveRegion) MapperFiles.allDatapoints(mira.getWorld()).getFirst();
        assertEquals("ship_berth", saved.getName());
        assertTrue(saved.getOptions().getTags().contains("id:north"));
        assertEquals(-3.5, saved.getLocation().getX());
        assertEquals(90, saved.getYaw());

        say(theo, new FindDatapoints());
        assertEquals(new Datapoints(true, List.of("arrival", "ship_berth"), List.of(berth)), toTheo.getLast());

        say(theo, new RemoveDatapoint(berth.getId()));
        assertEquals(new DatapointRemoved(berth.getId()), toMira.getLast());
        assertTrue(MapperFiles.allDatapoints(mira.getWorld()).isEmpty());
    }

    @Test
    @DisplayName("can be gone to, and Go looks at them")
    void goTo() {
        final String berth = place(berth("north")).getId();
        final String area = place(datapoint("dock", Shape.BOX, Map.of(), 100, 10, 100, 120, 14, 110)).getId();
        theo.setAllowFlight(true);
        for (String id : List.of(berth, area)) {
            say(theo, new GoTo(id));
            final Location at = theo.getEyeLocation();
            final Vector target = id.equals(berth) ? new Vector(-3.5, 64.5, 2.5) : new Vector(110, 12, 105);
            assertEquals(0, at.getDirection().angle(target.subtract(at.toVector())), 0.05, () -> at + " to " + id);
            assertTrue(theo.isFlying());
        }
        final Location there = theo.getLocation();
        say(theo, new GoTo("nothing"));
        assertEquals(there, theo.getLocation());
    }

    @Test
    @DisplayName("can be placed from the middle of a block, with negative coordinates too")
    void center() {
        centersOn(3.5, 64, 8.5, 3.2, 64.7, 8.9);
        centersOn(-3.5, -13, -0.5, -3.2, -12.3, -0.1);
    }

    private void centersOn(double x, double floor, double z, double fromX, double fromY, double fromZ) {
        mira.teleport(new Location(mira.getWorld(), fromX, fromY, fromZ, 30, 40));
        say(mira, new Center(false));
        assertEquals(new Location(mira.getWorld(), x, floor, z, 30, 40), mira.getLocation());
        say(mira, new Center(true));
        assertEquals(new Location(mira.getWorld(), x, floor + 0.5, z, 30, 40), mira.getLocation());
    }

    @Test
    @DisplayName("can be reached through blocks by builders in a build, and by nobody else")
    void noclip() {
        assertFalse(isLetThrough(mira));
        say(mira, new Noclip(true));
        assertEquals(new Noclip(true), toMira.getLast());
        assertTrue(mira.isFlying());
        assertTrue(isLetThrough(mira));
        assertFalse(isLetThrough(theo));

        mira.setGameMode(GameMode.ADVENTURE);
        assertFalse(isLetThrough(mira));
        say(mira, new Noclip(true));
        assertTrue(isLetThrough(mira));

        final World lobby = server.getWorlds().getFirst();
        mira.teleport(lobby.getSpawnLocation());
        assertTrue(toMira.contains(new Noclip(false)));
        assertFalse(isLetThrough(mira));
        toMira.clear();
        say(mira, new Noclip(true));
        final Location there = mira.getLocation();
        say(mira, new Center(true));
        assertEquals(List.of(), toMira);
        assertEquals(there, mira.getLocation());

        final List<Object> toVisitor = new ArrayList<>();
        final PlayerMock visitor = join("Visitor", toVisitor);
        visitor.teleport(theo.getLocation());
        say(visitor, new Noclip(true));
        assertFalse(isLetThrough(visitor));
        assertEquals(List.of(), toVisitor);
    }

    private static boolean isLetThrough(PlayerMock player) {
        final PlayerFailMoveEvent event = new PlayerFailMoveEvent(player, PlayerFailMoveEvent.FailReason.CLIPPED_INTO_BLOCK, false, true,
                player.getLocation(), player.getLocation().add(1, 0, 0));
        event.callEvent();
        return event.isAllowed();
    }

    @Test
    @DisplayName("show again for everyone when someone saves with Mapper")
    void savedWithMapper() throws IOException {
        final World world = mira.getWorld();
        final List<Region> saved = List.of(new PointRegion("note", new Location(world, 1, 2, 3)));
        MapperFiles.write(world, saved);
        toTheo.clear();
        new RegionsSavedEvent(world, file().toFile(), saved, mira).callEvent();
        assertEquals(List.of("note"), last(toTheo, Datapoints.class).getDatapoints().stream().map(Datapoint::getName).toList());
    }

    @Test
    @DisplayName("can have any shape, and a value that is part of the name")
    void shapes() {
        final List<Datapoint> placed = Stream.of(
                datapoint("route", Shape.PATH, Map.of("id", "walk"), 0, 1, 0, 5, 1, 0, 5, 1, 5),
                datapoint("dock", Shape.BOX, Map.of(), 4, 0, 4, 0, 4, 0),
                datapoint("map_area", Shape.POLYGON, Map.of("terrain", "beach"), 0, 0, 0, 1, 1, 1, 2, 0, 0, 3, 1, 1),
                datapoint("shopkeeper", Shape.PERSPECTIVE, Map.of("shop", "farmer"), 0.5, 0, 0.5)).map(this::place).toList();
        assertEquals(List.of("npc_route", "dock", "force_beach", "shops:farmer"), placed.stream().map(Datapoint::getName).toList());
        assertEquals(3, placed.getFirst().getPositions().size());
        assertTrue(MapperFiles.allDatapoints(mira.getWorld()).get(1).contains(new Location(mira.getWorld(), 2, 2, 2)));
        assertEquals(4, placed.get(2).getPositions().size());
        assertEquals(Map.of("terrain", "beach"), placed.get(2).getProperties());
        assertTrue(MapperFiles.allDatapoints(mira.getWorld()).get(2).getOptions().getTags().isEmpty());
    }

    @Test
    @DisplayName("are refused by the server when something is missing, wrong or doesn't exist")
    void refused() {
        assertProblem("Id is missing", "id", datapoint("ship_berth", Shape.PERSPECTIVE, Map.of(), 0, 0, 0));
        assertProblem("Shop isn't valid", "shop", datapoint("shopkeeper", Shape.PERSPECTIVE, Map.of("shop", "pirate"), 0, 0, 0));
        assertProblem("Ship berth can't have this shape", null, datapoint("ship_berth", Shape.BOX, Map.of("id", "a"), 0, 0, 0, 1, 1, 1));
        assertProblem("Ship berth: there is no south", "ship", datapoint("navigator", Shape.PERSPECTIVE, Map.of("ship", "south"), 0, 0, 0));
        assertProblem("Icon: there is no smiley", "icon", datapoint("map_icon", Shape.POINT, Map.of("icon", "smiley"), 0, 0, 0));
        assertProblem("Give the datapoint a name of up to 64 characters", null, named(" "));
        assertProblem("bad key isn't valid", "bad key", with(named("mine"), Map.of("bad key", "1")));
        assertProblem("With this name it is a Dock. Pick that type", null, new Datapoint(null, null, "dock", Shape.BOX,
                List.of(new Datapoint.Position(0, 0, 0), new Datapoint.Position(1, 1, 1)), 0, 0, Map.of()));
        assertTrue(Files.notExists(file()));

        assertProblem("Ship: there is no ship9", "structure",
                datapoint("ship_berth", Shape.PERSPECTIVE, Map.of("id", "a", "structure", "ship9"), 0, 0, 0));
        assertProblem("Ship: there is no Ship1", "structure",
                datapoint("ship_berth", Shape.PERSPECTIVE, Map.of("id", "a", "structure", "Ship1"), 0, 0, 0));
        assertProblem("Skin: there is no skin_king", "skin", datapoint("npc", Shape.PERSPECTIVE, Map.of("name", "Ada", "skin", "skin_king"), 0, 0, 0));
        place(datapoint("ship_berth", Shape.PERSPECTIVE, Map.of("id", "a", "structure", "ship1"), 0, 0, 0));
        place(datapoint("npc", Shape.PERSPECTIVE, Map.of("name", "Ada", "skin", "skin_farmer"), 0, 0, 0));
        final Datapoint north = place(berth("north"));
        assertProblem("Another Ship berth is already called north", "id", berth("north"));
        assertProblem("Another Ship berth is already called North", "id", datapoint("ship_berth", Shape.PERSPECTIVE, Map.of("ID ", "North "), 0, 0, 0));
        assertProblem("Id is missing", "id", berth(" "));
        assertProblem("Particle: there is no dust", "particle", datapoint("prop", Shape.PERSPECTIVE, Map.of("particle", "dust"), 0, 0, 0));
        place(datapoint("navigator", Shape.PERSPECTIVE, Map.of("ship", "north"), 0, 0, 0));
        place(with(north, Map.of("id", "north", "note", "ours")));
    }

    private void assertProblem(String problem, String property, Datapoint datapoint) {
        assertEquals(new DatapointAnswer(7, problem, property), put(datapoint));
    }

    @Test
    @DisplayName("can have no type, with a name and properties of one's own")
    void withoutType() {
        final Datapoint placed = place(named("Secret door"));
        assertNull(placed.getType());
        assertEquals(Map.of("mood", "calm"), placed.getProperties());
    }

    @Test
    @DisplayName("can become another type, also one that goes by a tag")
    void otherType() {
        final Datapoint berth = place(berth("north"));
        final Datapoint icon = place(new Datapoint(berth.getId(), "map_icon", null, Shape.PERSPECTIVE, berth.getPositions(), 0, 0, Map.of("icon", "red_x")));
        assertEquals("map_icon", icon.getName());
        assertEquals(berth.getId(), icon.getId());
    }

    @Test
    @DisplayName("arrive in several messages when one can't hold them")
    void many() throws IOException {
        final World world = mira.getWorld();
        final RegionOptions options = tags("note:" + "x".repeat(200_000));
        MapperFiles.write(world, IntStream.range(0, 7).<Region>mapToObj(index -> new PointRegion("note", new Location(world, index, 0, 0), options)).toList());
        say(mira, new FindDatapoints());
        final List<Datapoints> parts = toMira.stream().map(Datapoints.class::cast).toList();
        assertEquals(List.of(true, false), parts.stream().map(Datapoints::isFirst).toList());
        assertEquals(7, parts.stream().mapToInt(part -> part.getDatapoints().size()).sum());

        final Region huge = new PointRegion("huge", mira.getLocation(), tags("note:" + "x".repeat(2_000_000)));
        MapperFiles.write(world, List.of(huge, new PointRegion("small", mira.getLocation())));
        toMira.clear();
        say(mira, new FindDatapoints());
        assertEquals(List.of("small"), toMira.stream().flatMap(part -> ((Datapoints) part).getDatapoints().stream()).map(Datapoint::getName).toList());
    }

    @Test
    @DisplayName("stay as they were saved when another one changes")
    void untouched() throws IOException {
        final World world = mira.getWorld();
        final Location at = new Location(world, 1, 2, 3, 4, 5);
        final List<Region> old = List.of(
                new PerspectiveRegion("Spawnpoint_Red ", at, tags("Mood:Calm", "marker")),
                new PerspectiveRegion("npc_resident", at, tags("name:Ada", "walk:slow")),
                new PathRegion("npc_route", List.of(at, at.clone().add(1, 0, 0)), tags("id:ada")),
                new PolygonRegion("force_ocean", List.of(new CuboidRegion("force_ocean", at, at.clone().add(2, 2, 2)))),
                new PointRegion("something", at));
        MapperFiles.write(world, old);
        final List<String> before = lines(world).subList(1, 5);

        say(mira, new FindDatapoints());
        final List<Datapoint> shown = last(toMira, Datapoints.class).getDatapoints();
        assertEquals(List.of("game_team_spawn", "npc", "route", "map_area"), shown.stream().map(Datapoint::getType).limit(4).toList());
        assertNull(shown.getLast().getType());
        assertEquals(Map.of("team", "red", "Mood", "Calm", "marker", ""), shown.getFirst().getProperties());

        final Datapoint moved = place(with(shown.getFirst(), Map.of("team", "red", "Mood", "Calm", "marker", "", "new", "1")));
        assertEquals("Spawnpoint_Red ", moved.getName());
        assertEquals(before, lines(world).subList(1, 5));
        final Region changed = MapperFiles.allDatapoints(world).getFirst();
        assertEquals(old.getFirst().getId(), changed.getId());
        assertEquals(RegionColor.PURPLE, changed.getOptions().getColor());

        // Its walk needs a route, but it was already that way
        place(shown.get(1));
        place(shown.getLast());
    }

    @Test
    @DisplayName("keep the direction of each point, which the mod doesn't show")
    void directions() throws IOException {
        final World world = mira.getWorld();
        final List<Location> stops = List.of(new Location(world, 0, 64, 0, 90, 10), new Location(world, 5, 64, 0, -45, 0),
                new Location(world, 0, 64, 0, 180, 0));
        final Location spot = new Location(world, 9, 64, 9, 30, 5);
        MapperFiles.write(world, List.of(new PathRegion("npc_route", stops, tags("id:ada")), new PointRegion("chest", spot)));
        say(mira, new FindDatapoints());
        final List<Datapoint> shown = last(toMira, Datapoints.class).getDatapoints();
        final Datapoint route = shown.getFirst();
        final List<Datapoint.Position> at = route.getPositions();
        final Datapoint.Position elsewhere = new Datapoint.Position(7, 64, 7);

        place(with(route, Map.of("id", "bob")));
        assertEquals(stops, stopsOf(world));
        place(with(shown.getLast(), Map.of("locked", "")));
        assertEquals(spot, ((PointRegion) MapperFiles.allDatapoints(world).getLast()).getLocation());

        // Moving a path draws all of it again, so the clicks are a little off
        place(through(route, List.of(new Datapoint.Position(0.4, 64, 0.3), new Datapoint.Position(4.6, 64, 0.2), elsewhere, at.get(2))));
        assertEquals(List.of(90f, -45f, 0f, 180f), stopsOf(world).stream().map(Location::getYaw).toList());
        assertEquals(10, stopsOf(world).getFirst().getPitch());
        place(through(route, List.of(at.get(0), at.get(1), at.get(2))));
        assertEquals(stops, stopsOf(world));

        place(through(route, List.of(at.get(0), elsewhere, at.get(2))));
        assertEquals(List.of(stops.get(0), new Location(world, 7, 64, 7, -45, 0), stops.get(2)), stopsOf(world));
        place(through(route, List.of(elsewhere, at.get(0), at.get(2))));
        assertEquals(List.of(-45f, 90f, 180f), stopsOf(world).stream().map(Location::getYaw).toList());
    }

    private static Datapoint through(Datapoint old, List<Datapoint.Position> positions) {
        return new Datapoint(old.getId(), old.getType(), old.getName(), old.getShape(), positions, 0, 0, old.getProperties());
    }

    private static List<Location> stopsOf(World world) {
        return ((PathRegion) MapperFiles.allDatapoints(world).getFirst()).getPoints();
    }

    private static RegionOptions tags(String... tags) {
        return RegionOptions.builder().color(RegionColor.PURPLE).tags(new LinkedHashSet<>(List.of(tags))).build();
    }

    /** What each datapoint looks like in the file. */
    private static List<String> lines(World world) {
        return MapperFiles.allDatapoints(world).stream().map(datapoint -> new JsonExportStrategy().serialize(List.of(datapoint))).toList();
    }

    @Test
    @DisplayName("aren't lost when two people change different ones, or when someone changes one that is gone")
    void together() {
        final Datapoint one = place(berth("one"));
        final Datapoint two = place(berth("two"));
        say(theo, new PutDatapoint(1, with(two, Map.of("id", "2"))));
        place(with(one, Map.of("id", "1")));
        say(mira, new FindDatapoints());
        assertEquals(List.of("1", "2"), last(toMira, Datapoints.class).getDatapoints().stream().map(placed -> placed.getProperties().get("id")).toList());

        say(theo, new RemoveDatapoint(one.getId()));
        assertProblem("Someone else deleted this datapoint", null, one);
    }

    private static Datapoint model(String id, Map<String, String> properties) {
        return new Datapoint(id, "model", "", Shape.PERSPECTIVE, List.of(new Datapoint.Position(0.25, 64, -7.5)), -45, 0, properties);
    }

    @Test
    @DisplayName("aren't needed for a model, which everyone sees come, change and go as part of the world")
    void models() {
        final World world = mira.getWorld();
        final Datapoint placed = place(model(null, Map.of("model", "skin_farmer")));
        assertEquals(new DatapointChanged(placed), toTheo.getLast());
        assertEquals(PlacedModel.builder().model("skin_farmer").build(), PlacedModel.of(marker(world, placed)).orElseThrow());
        assertEquals(new Location(world, 0.25, 64, -7.5, -45, 0), marker(world, placed).getLocation());
        assertTrue(Files.notExists(file()));

        final Map<String, String> all = Map.of("model", "skin_farmer", "skin", "skin_farmer", "size", "1.5", "speed", "0.5", "color", "red,head=ffffff", "animation", "wave");
        final Datapoint changed = place(model(placed.getId(), all));
        assertEquals(all, changed.getProperties());
        assertNull(marker(world, placed));
        say(theo, new FindDatapoints());
        assertEquals(List.of(changed), last(toTheo, Datapoints.class).getDatapoints());

        for (String speed : List.of("11", "0.0005", "-1", "NaN")) {
            say(mira, new PutDatapoint(7, model(null, Map.of("model", "skin_farmer", "speed", speed))));
            assertEquals("speed", last(toMira, DatapointAnswer.class).getProperty());
        }

        // Someone who opened it before the change still has its first id
        final Datapoint again = place(model(placed.getId(), Map.of("model", "skin_farmer", "size", "2.0")));
        say(theo, new FindDatapoints());
        assertEquals(List.of(again), last(toTheo, Datapoints.class).getDatapoints());
        final Entity marker = marker(world, again);
        say(theo, new RemoveDatapoint(placed.getId()));
        assertNull(marker(world, again));
        new EntityRemoveFromWorldEvent(marker, world).callEvent();
        assertEquals(new DatapointRemoved(again.getId()), toMira.getLast());
        assertProblem("This model was deleted, or it is too far away", null, again);
    }

    private static Entity marker(World world, Datapoint model) {
        return world.getEntity(UUID.fromString(model.getId()));
    }

    @Test
    @DisplayName("aren't placed while a builder only aims a model, which ends when they leave")
    void aiming() {
        say(mira, new AimModel(model(null, Map.of("model", "skin_farmer", "size", "2.0", "skin", "")), 0));
        final Marker aimed = PlacedModel.aimedBy(mira).orElseThrow();
        assertEquals(PlacedModel.builder().model("skin_farmer").size(2).build(), PlacedModel.of(aimed).orElseThrow());
        assertEquals(-45, aimed.getYaw());
        assertTrue(mira.getWorld().getEntitiesByClass(Marker.class).isEmpty());

        say(mira, new AimModel(model(null, Map.of("model", "lamp")), 0));
        assertTrue(PlacedModel.aimedBy(mira).isEmpty());
        say(mira, new AimModel(model(null, Map.of("model", "skin_farmer")), 0));
        mira.teleport(server.getWorlds().getFirst().getSpawnLocation());
        assertTrue(PlacedModel.aimedBy(mira).isEmpty());
        say(mira, new AimModel(model(null, Map.of("model", "skin_farmer")), 0));
        assertTrue(PlacedModel.aimedBy(mira).isEmpty());
    }

    @Test
    @DisplayName("show to one builder who only looks at them, with the animations they have")
    void previews() {
        final PlacedModel dancing = PlacedModel.builder().model("skin_farmer").animation("dance").build();
        say(mira, new AimModel(model(null, Map.of("model", "skin_farmer", "animation", "dance")), 2.5));
        final Marker looked = PlacedModel.aimedBy(mira).orElseThrow();
        assertEquals(dancing, PlacedModel.of(looked).orElseThrow());
        assertEquals(Optional.of(2.5), PlacedModel.roomOf(looked));
        assertTrue(PlacedModel.aimedBy(theo).isEmpty());
        assertTrue(mira.getWorld().getEntitiesByClass(Marker.class).isEmpty());

        say(mira, new AimModel(model(null, Map.of("model", "skin_farmer")), 0));
        assertTrue(PlacedModel.aimedBy(mira).flatMap(PlacedModel::roomOf).isEmpty());
        say(mira, new AimModel(model(null, Map.of("model", "skin_farmer")), 5000));
        assertTrue(PlacedModel.aimedBy(mira).isEmpty());
        say(mira, new AimModel(model(null, Map.of("model", "skin_farmer")), 2.5));
        say(mira, new AimModel(null, 0));
        assertTrue(PlacedModel.aimedBy(mira).isEmpty());

        say(mira, new FindAnimations("skin_farmer"));
        assertEquals(new ModelAnimations("skin_farmer", List.of()), toMira.getLast());
        final Model farmer = mock(Model.class);
        final Animation any = mock(Animation.class);
        when(farmer.getAnimations()).thenReturn(Map.of("idle", any, "dance", any));
        when(server.getServicesManager().load(Forma.class).model("skin_farmer")).thenReturn(Optional.of(farmer));
        say(mira, new FindAnimations("skin_farmer"));
        assertEquals(new ModelAnimations("skin_farmer", List.of("dance", "idle")), toMira.getLast());
    }

    private static Datapoint prop(Map<String, String> properties, double x) {
        return datapoint("prop", Shape.PERSPECTIVE, properties, x, 64, 0.5);
    }

    private static List<PlacedModel> shownIn(World world) {
        return PlacedModel.shownIn(world).stream().map(marker -> PlacedModel.of(marker).orElseThrow()).toList();
    }

    @Test
    @DisplayName("of props show their model, which is never part of the world")
    void propModels() {
        final World world = mira.getWorld();
        final Datapoint lantern = place(prop(Map.of("model", "skin_farmer", "idle", "glow", "size", "2", "sound", "block.fire.ambient"), 0.5));
        place(prop(Map.of("name", "Hotspot"), 3.5));
        final PlacedModel look = PlacedModel.builder().model("skin_farmer").size(2).animation("glow").build();
        assertEquals(List.of(look), shownIn(world));
        final Marker marker = PlacedModel.shownIn(world).getFirst();
        assertEquals(new Location(world, 0.5, 64, 0.5, 90, 0), marker.getLocation());

        // Nothing flickers when another datapoint changes
        place(berth("north"));
        assertSame(marker, PlacedModel.shownIn(world).getFirst());
        place(with(lantern, Map.of("model", "skin_farmer")));
        assertEquals(List.of(PlacedModel.builder().model("skin_farmer").build()), shownIn(world));
        say(mira, new RemoveDatapoint(lantern.getId()));
        assertEquals(List.of(), shownIn(world));
        assertTrue(world.getEntitiesByClass(Marker.class).isEmpty());
    }

    @Test
    @DisplayName("of props that only show a model can become placed models that look the same")
    void turned() {
        final World world = mira.getWorld();
        final Datapoint one = place(prop(Map.of("model", "skin_farmer", "skin", "skin_farmer", "size", "1.5", "color", "red", "idle", "wave"), 0.5));
        final Datapoint clicked = place(prop(Map.of("model", "skin_farmer", "interact", "market"), 1.5));
        place(prop(Map.of("model", "skin_farmer"), 2.5));
        place(prop(Map.of("model", "skin_farmer"), 3.5));

        say(mira, new TurnIntoModels(clicked.getId()));
        assertEquals(4, MapperFiles.allDatapoints(world).size());
        toTheo.clear();
        say(mira, new TurnIntoModels(one.getId()));
        assertEquals(new DatapointRemoved(one.getId()), last(toTheo, DatapointRemoved.class));
        assertEquals(3, MapperFiles.allDatapoints(world).size());
        final Marker marker = world.getEntitiesByClass(Marker.class).iterator().next();
        assertEquals(PlacedModel.builder().model("skin_farmer").skin("skin_farmer").size(1.5F).color("red").animation("wave").build(), PlacedModel.of(marker).orElseThrow());
        assertEquals(new Location(world, 0.5, 64, 0.5, 90, 0), marker.getLocation());

        say(mira, new TurnIntoModels(null));
        assertEquals(Component.translatable("buildserver.datapoint.turned", NamedTextColor.GREEN, Component.text("2")), lastMessage());
        assertEquals(3, world.getEntitiesByClass(Marker.class).size());
        assertEquals(List.of(clicked.getId()), MapperFiles.allDatapoints(world).stream().map(datapoint -> datapoint.getId().toString()).toList());
        assertEquals(1, shownIn(world).size());
    }

    @Test
    @DisplayName("of a prop stay when it can't become a model")
    void notTurned() throws IOException {
        final World world = mira.getWorld();
        final RegionOptions huge = tags("model:skin_farmer", "size:40");
        MapperFiles.write(world, List.of(new PerspectiveRegion("prop", new Location(world, 0, 64, 0), huge)));
        say(mira, new TurnIntoModels(null));
        assertEquals(Component.translatable("buildserver.datapoint.value", NamedTextColor.RED, Component.text("Size")), lastMessage());
        assertEquals(1, MapperFiles.allDatapoints(world).size());
        assertTrue(world.getEntitiesByClass(Marker.class).isEmpty());
    }

    @Test
    @DisplayName("of a model are refused when it can't be shown")
    void wrongModels() {
        assertProblem("Model is missing", "model", model(null, Map.of()));
        assertProblem("Model: there is no lamp", "model", model(null, Map.of("model", "lamp")));
        assertProblem("Size isn't valid", "size", model(null, Map.of("model", "skin_farmer", "size", "0")));
        assertProblem("Colour isn't valid", "color", model(null, Map.of("model", "skin_farmer", "color", "warm")));
        assertTrue(mira.getWorld().getEntitiesByClass(Marker.class).isEmpty());
    }

    @Test
    @DisplayName("can only be changed by builders, inside a build")
    void guarded() throws IOException {
        final PlayerMock visitor = join("Visitor", new ArrayList<>());
        visitor.teleport(mira.getLocation());
        final Datapoint kept = place(berth("north"));
        say(visitor, new PutDatapoint(1, berth("south")));
        say(visitor, new RemoveDatapoint(kept.getId()));
        assertEquals(1, MapperFiles.allDatapoints(mira.getWorld()).size());

        theo.teleport(server.getWorlds().getFirst().getSpawnLocation());
        toTheo.clear();
        say(theo, new PutDatapoint(1, berth("south")));
        say(theo, new RemoveDatapoint(kept.getId()));
        say(theo, new FindDatapoints());
        assertEquals(List.of(), toTheo);

        say(mira, new PutDatapoint(1, null));
        say(mira, new PutDatapoint(1, datapoint("dock", Shape.BOX, Map.of(), 0, 0, 0)));
        say(mira, new PutDatapoint(1, datapoint("ship_berth", Shape.PERSPECTIVE, Map.of("id", "a"), 1e9, 0, 0)));
        assertEquals(1, MapperFiles.allDatapoints(mira.getWorld()).size());

        // A broken file would come back without the datapoints that are still in it
        Files.writeString(file(), "[{");
        assertProblem("The datapoint could not be saved. Try again in a moment", null, berth("south"));
        assertEquals("[{", Files.readString(file()));
        say(mira, new RemoveDatapoint(kept.getId()));
        assertEquals(Component.translatable("buildserver.datapoint.delete-failed", NamedTextColor.RED), lastMessage());
    }

    private Component lastMessage() {
        Component last = null;
        for (Component message = mira.nextComponentMessage(); message != null; message = mira.nextComponentMessage()) {
            last = message;
        }
        return last;
    }

    @Test
    @DisplayName("that Mapper can't read stop every change, since it would drop them")
    void unreadable() throws IOException {
        place(berth("north"));
        final String broken = Files.readString(file()).replace("PerspectiveRegion", "FutureRegion");
        Files.writeString(file(), broken);
        assertProblem("The datapoint could not be saved. Try again in a moment", null, berth("south"));
        assertEquals(broken, Files.readString(file()));
    }

    @Test
    @DisplayName("come with their types when the mod starts, and with the values the server knows")
    void typesAndChoices() {
        say(mira, new Hello(Hello.PROTOCOL));
        assertTrue(last(toMira, DatapointTypeList.class).getTypes().size() > 40);
        assertNotNull(last(toMira, Datapoints.class));

        say(mira, new FindChoices("shown_item", "item", "Diamond_S"));
        final Choices choices = last(toMira, Choices.class);
        assertEquals(choices.getFound(), choices.getValues().size());
        assertTrue(choices.getValues().contains("diamond_sword"));
        say(mira, new FindChoices("ship_berth", "structure", ""));
        assertEquals(List.of("camps/barracks_2", "ship1"), last(toMira, Choices.class).getValues());
        say(mira, new FindChoices("npc", "skin", "farmer"));
        assertEquals(List.of("skin_farmer"), last(toMira, Choices.class).getValues());
        say(mira, new FindChoices("nothing", "item", ""));
        assertEquals(0, last(toMira, Choices.class).getFound());
    }
}
