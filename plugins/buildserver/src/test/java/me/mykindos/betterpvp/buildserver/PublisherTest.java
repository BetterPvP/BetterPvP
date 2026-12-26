package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.entity.TeleportFlag;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.FindBuilds;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.MissingModel;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.buildmod.protocol.PublishBuild;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
import me.mykindos.betterpvp.datapoints.DatapointFiles;
import me.mykindos.betterpvp.datapoints.PathRegion;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.datapoints.Region;
import me.mykindos.betterpvp.datapoints.RegionOptions;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

@DisplayName("Publishing")
class PublisherTest {

    /** As Mapper saved them. */
    private static final String SPAWN_DATAPOINTS = """
            [{"@ctype": "PerspectiveRegion", "id": "4b1d0000-0000-4000-8000-000000000001", "name": "ship_arrive", "location": {"x": 1.5, "y": 64.0, "z": 1.5}, "options": {"color": "WHITE", "tags": []}, "yaw": 90.0, "pitch": 0.0},
             {"@ctype": "PerspectiveRegion", "id": "4b1d0000-0000-4000-8000-000000000002", "name": "Ship_Berth", "location": {"x": 1.5, "y": 64.0, "z": 2.5}, "options": {"color": "WHITE", "tags": ["id:south"]}, "yaw": 90.0, "pitch": 0.0}]""";

    @TempDir
    private Path storeFolder;
    @TempDir
    private Path assetFolder;
    @TempDir
    private Path disk;
    private final List<Object> sent = new ArrayList<>();
    private FolderAssets assets;
    private ServerMock server;
    private BuildServerPlugin plugin;
    private PlayerMock mira;

    @BeforeEach
    void boot() throws IOException {
        assets = new FolderAssets(assetFolder);
        final Path spawn = assets.publish("spawn", null);
        Files.write(spawn.resolve("level.dat"), Worlds.level(1));
        Files.writeString(spawn.resolve("region.mca"), "old spawn");
        Files.writeString(spawn.resolve("old.json"), "old");
        server = MockBukkit.mock(new ServerMock() {
            @Override
            public World createWorld(WorldCreator creator) {
                final WorldMock world = new BuildsTest.SavedWorld(creator, disk.resolve("dimensions")
                        .resolve(creator.key().getNamespace()).resolve(creator.key().getKey()));
                addWorld(world);
                return world;
            }
        });
        plugin = BuildsTest.StoredPlugin.load(new FolderStore(storeFolder), assets);
        mira = new PlayerMock(server, "Mira") {
            @Override
            public void sendPluginMessage(Plugin source, String channel, byte[] message) {
                sent.add(BuildModCodec.decode(message).orElseThrow());
            }

            @Override
            public CompletableFuture<Boolean> teleportAsync(Location location, PlayerTeleportEvent.TeleportCause cause, TeleportFlag... flags) {
                return CompletableFuture.completedFuture(teleport(location, cause));
            }
        };
        mira.addAttachment(plugin, Builders.PERMISSION, true);
        mira.addAttachment(plugin, Builders.LEAD_PERMISSION, true);
        server.addPlayer(mira);
        tell(new CreateBuild("New spawn", null));
        Files.createDirectories(folder());
        Files.writeString(folder().resolve("region.mca"), "new spawn");
        mira.getWorld().setSpawnLocation(new Location(mira.getWorld(), 5, 90, -7));
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    private Path folder() {
        return mira.getWorld().getWorldPath();
    }

    private void tell(Object message) {
        sent.clear();
        server.getMessenger().dispatchIncomingMessage(mira, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
        // Some of the work happens beside the main thread
        for (int round = 0; round < 30; round++) {
            ForkJoinPool.commonPool().awaitQuiescence(5, TimeUnit.SECONDS);
            server.getScheduler().performOneTick();
        }
    }

    private String lastMessage() {
        String key = null;
        for (Component message = mira.nextComponentMessage(); message != null; message = mira.nextComponentMessage()) {
            key = ((TranslatableComponent) message).key();
        }
        return key;
    }

    private BuildPage.Build listed(String name) {
        tell(new FindBuilds("", 0));
        return ((BuildPage) sent.getLast()).getBuilds().stream().filter(build -> build.getName().equals(name)).findAny().orElseThrow();
    }

    @Test
    @DisplayName("a build goes live as a place with its own blocks and spawn, and the place keeps its rules")
    void goesLive() throws IOException {
        Files.writeString(folder().resolve("dataPoints.json"), SPAWN_DATAPOINTS);
        tell(new PublishBuild("New spawn", "Spawn"));

        assertEquals("buildserver.publish.live", lastMessage());
        final AssetVersion version = assets.versions.getLast();
        assertEquals(List.of("spawn", "New spawn", "Mira"), List.of(version.getAsset(), version.getBuild(), assets.authors.getLast()));
        assertEquals("new spawn", Files.readString(assets.newest().resolve("region.mca")));
        assertEquals(SPAWN_DATAPOINTS, Files.readString(assets.newest().resolve("dataPoints.json")));
        assertFalse(Files.exists(assets.newest().resolve("old.json")));
        final CompoundBinaryTag level = Worlds.readLevel(assets.newest().resolve("level.dat"));
        assertEquals(List.of(1, 5, 90, -7), List.of(level.getInt("DataVersion"), level.getInt("SpawnX"), level.getInt("SpawnY"), level.getInt("SpawnZ")));
        assertTrue(listed("New spawn").isLive());
    }

    @Test
    @DisplayName("what was live before stays in the list, and can go live again")
    void goesBack() throws IOException {
        Files.writeString(folder().resolve("dataPoints.json"), SPAWN_DATAPOINTS);
        tell(new PublishBuild("New spawn", "Spawn"));
        assertFalse(listed("Spawn").isLive());

        tell(new EnterBuild("Spawn"));
        assertEquals("old spawn", Files.readString(folder().resolve("region.mca")));
        Files.writeString(folder().resolve("dataPoints.json"), SPAWN_DATAPOINTS);
        tell(new PublishBuild("Spawn", "Spawn"));
        assertEquals("old spawn", Files.readString(assets.newest().resolve("region.mca")));
        assertTrue(listed("Spawn").isLive());
        assertEquals(new BuildPage.Build("New spawn", List.of(), false, false, 0), listed("New spawn"));
    }

    @Test
    @DisplayName("a live world that didn't come from a build is kept as it is, also when a build has its name")
    void keepsWhatIsLive() throws IOException {
        tell(new EnterBuild("Spawn"));
        Files.writeString(folder().resolve("region.mca"), "edited spawn");
        Files.writeString(folder().resolve("dataPoints.json"), SPAWN_DATAPOINTS);
        tell(new PublishBuild("Spawn", "Spawn"));
        assertEquals("edited spawn", Files.readString(assets.newest().resolve("region.mca")));

        tell(new EnterBuild("Spawn 2"));
        assertEquals("old spawn", Files.readString(folder().resolve("region.mca")));
    }

    @Test
    @DisplayName("datapoints work in a build whose game mode is Build")
    void dropsBuildMode() throws IOException {
        Files.writeString(folder().resolve("metadata.json"), "{\"name\":\"Dock\",\"gameMode\":\"Build\"}");
        tell(new PublishBuild("New spawn", null));
        assertEquals("{\"name\":\"Dock\"}", Files.readString(assets.newest().resolve("metadata.json")));
    }

    @Test
    @DisplayName("the datapoints are where a default world has them and where a template has them, in the newer folder layout")
    void newerLayout() throws IOException {
        final Path spawn = assets.publish("spawn", null);
        final Path overworld = spawn.resolve("dimensions/minecraft/overworld");
        Files.write(spawn.resolve("level.dat"), Worlds.level(1));
        Files.writeString(Files.createDirectories(overworld.resolve("region")).resolve("r.0.0.mca"), "old spawn");
        Files.writeString(folder().resolve("dataPoints.json"), SPAWN_DATAPOINTS);
        Files.writeString(folder().resolve("metadata.json"), "{\"gameMode\":\"Build\"}");
        Files.writeString(Files.createDirectories(folder().resolve("region")).resolve("r.0.0.mca"), "new spawn");
        tell(new PublishBuild("New spawn", "Spawn"));

        assertEquals("new spawn", Files.readString(assets.newest().resolve("dimensions/minecraft/overworld/region/r.0.0.mca")));
        assertFalse(Files.exists(assets.newest().resolve("region")));
        for (Path world : List.of(assets.newest(), assets.newest().resolve("dimensions/minecraft/overworld"))) {
            assertEquals(SPAWN_DATAPOINTS, Files.readString(world.resolve("dataPoints.json")));
            assertEquals("{}", Files.readString(world.resolve("metadata.json")));
        }
    }

    @Test
    @DisplayName("a build that went live is not reported as failed when the list can't be read after it")
    void listFailsAfterwards() {
        assets.downAfterPublish = true;
        tell(new PublishBuild("New spawn", null));
        assertEquals("buildserver.publish.done", lastMessage());
    }

    @Test
    @DisplayName("a build can be published without a place, and then nothing live changes")
    void withoutPlace() throws IOException {
        tell(new PublishBuild("New spawn", null));

        assertEquals("buildserver.publish.done", lastMessage());
        assertEquals("builds/build--004eew-0020spawn", assets.versions.getLast().getAsset());
        assertEquals(90, Worlds.readLevel(assets.newest().resolve("level.dat")).getInt("SpawnY"));
        assertTrue(listed("Spawn").isLive());
        assertEquals(new BuildPage.Build("New spawn", List.of("Mira"), false, false, 0), listed("New spawn"));
    }

    @Test
    @DisplayName("the mod is told what each place needs, and a build without it is refused")
    void needsDatapoints() throws IOException {
        Files.writeString(folder().resolve("dataPoints.json"), """
                [{"@ctype": "PerspectiveRegion", "id": "4b1d0000-0000-4000-8000-000000000001", "name": "ship_arrive", "location": {"x": 1.5, "y": 64.0, "z": 1.5}, "options": {"color": "WHITE", "tags": []}, "yaw": 90.0, "pitch": 0.0},
                 {"@ctype": "PointRegion", "id": "4b1d0000-0000-4000-8000-000000000002", "name": "ship_berth", "location": {"x": 1.5, "y": 64.0, "z": 2.5}, "options": {"color": "WHITE", "tags": []}}]""");
        tell(new Press(Press.PUBLISH));
        final PublishOptions options = (PublishOptions) sent.getLast();
        assertEquals("New spawn", options.getBuild());
        assertEquals(new PublishOptions.Place("Spawn", "Spawn", List.of(new PublishOptions.Datapoint("ship_arrive", true),
                new PublishOptions.Datapoint("ship_berth", false))), options.getPlaces().getFirst());

        tell(new PublishBuild("New spawn", "Spawn"));
        assertEquals("buildserver.publish.missing", lastMessage());
        assertEquals(1, assets.versions.size());
    }

    /** What a build with these datapoints is refused for. */
    private String refusal(Region... datapoints) throws IOException {
        DatapointFiles.write(mira.getWorld().getWorldPath(), List.of(datapoints));
        lastMessage();
        tell(new PublishBuild("New spawn", null));
        String shown = null;
        for (Component message = mira.nextComponentMessage(); message != null; message = mira.nextComponentMessage()) {
            shown = PlainTextComponentSerializer.plainText().serialize(GlobalTranslator.render(message, Locale.ENGLISH));
        }
        return shown;
    }

    private Region facing(String name, String... tags) {
        return new PerspectiveRegion(name, new Location(mira.getWorld(), 1.5, 64, -3.5), tagged(tags));
    }

    private Region path(String... tags) {
        return new PathRegion("npc_route", List.of(mira.getLocation(), mira.getLocation()), tagged(tags));
    }

    private static RegionOptions tagged(String... tags) {
        return RegionOptions.builder().tags(Set.of(tags)).build();
    }

    @Test
    @DisplayName("a datapoint that lacks something or names something that isn't there stops the build from going live, and the message says which")
    void checksDatapoints() throws IOException {
        final String npc = "New spawn can't be published because of the NPC at 1 64 -4. ";
        assertEquals("Id is missing", refusal(path()).split("\\. ")[1]);
        assertEquals(npc + "Route: there is no harbour", refusal(facing("npc_resident", "name:Cobb", "route:harbour"), path("id:market")));
        assertEquals("New spawn can't be published because of the Navigator at 1 64 -4. Ship berth: there is no north",
                refusal(facing("npc_navigator", "ship:north"), facing("ship_berth", "id:south")));
        assertEquals("New spawn can't be published because of the Shown item at 1 64 -4. NPC: there is no cobb",
                refusal(facing("npc_display", "resident:cobb", "item:bread")));
        assertEquals("New spawn can't be published because of the Shown item at 1 64 -4. Item: there is no bred",
                refusal(facing("npc_display", "resident:cobb", "item:bred"), facing("npc_resident", "name:Cobb", "id:cobb")));
        assertEquals("New spawn can't be published because of the Camera at 1 64 -4. Another Camera is already called harbour",
                refusal(facing("camera", "id:harbour"), facing("camera", "id:Harbour")));
        assertEquals("New spawn can't be published because of the Prop at 1 64 -4. Colour isn't valid", refusal(facing("prop", "model:lamp", "color:warm")));
        assertEquals("New spawn can't be published because of the Prop at 1 64 -4. Particle: there is no smoek", refusal(facing("prop", "particle:smoek")));
        assertEquals(1, assets.versions.size());

        assertEquals("New spawn is published", refusal(facing("npc_resident", "name:Cobb", "id:Cobb", "route:Harbour", "mode:Backtrack"), path("id:harbour"),
                facing("npc_display", "resident:cobb", "item:bread"), facing("npc_navigator", "ship:north"), facing("ship_berth", "id:north"), facing("something_else", "route:none")));
    }

    @Test
    @DisplayName("a datapoint with the name of a type and a shape that type can't have stops the build from going live")
    void checksShapes() throws IOException {
        assertEquals("New spawn can't be published because of the NPC at 1 64 -4. NPC can't have this shape",
                refusal(new PointRegion("npc_resident", new Location(mira.getWorld(), 1.5, 64, -3.5), tagged("name:Cobb"))));
        assertEquals("New spawn can't be published because of the Resource area at 1 64 -4. Resource area can't have this shape", refusal(facing("Copper_Mine")));
        assertEquals("New spawn can't be published because of the Route at 1 64 -4. Route can't have this shape",
                refusal(new PathRegion("npc_route", List.of(new Location(mira.getWorld(), 1.5, 64, -3.5)), tagged("id:short"))));
        assertEquals(1, assets.versions.size());
    }

    @Test
    @DisplayName("only lead builders on a server that may publish can do it")
    void onlyLeads() {
        assertTrue(hasButton());
        mira.addAttachment(plugin, Builders.LEAD_PERMISSION, false);
        assertFalse(hasButton());
        tell(new PublishBuild("New spawn", null));
        tell(new Press(Press.PUBLISH));
        assertEquals(List.of(), sent);
        assertEquals(1, assets.versions.size());

        mira.addAttachment(plugin, Builders.LEAD_PERMISSION, true);
        assets.readOnly = true;
        assertFalse(hasButton());
        tell(new PublishBuild("New spawn", null));
        assertEquals(1, assets.versions.size());
    }

    private boolean hasButton() {
        tell(new Hello(Hello.PROTOCOL));
        return ((Buttons) sent.getLast()).getButtons().stream().anyMatch(button -> button.getAction().equals(Press.PUBLISH));
    }

    @Test
    @DisplayName("a publish that fails says so, and the next one works")
    void fails() {
        assets.down = true;
        tell(new PublishBuild("New spawn", null));
        assertEquals("buildserver.publish.failed", lastMessage());
        assets.down = false;
        tell(new PublishBuild("New spawn", null));
        assertEquals("buildserver.publish.done", lastMessage());
        for (PublishBuild request : Arrays.asList(new PublishBuild("Another", null), new PublishBuild("New spawn", "Nowhere"))) {
            tell(request);
            assertEquals("buildserver.publish.no-build", lastMessage());
        }
    }

    /** Saves two models in the build, one of which has the look of another one. */
    private void placeModels() throws IOException {
        final CompoundBinaryTag chunk = CompoundBinaryTag.builder().put("Entities", ListBinaryTag.from(List.of(
                marker(Map.of("betterpvp:placed_model", "lamp", "betterpvp:placed_skin", "old_lamp")),
                marker(Map.of("betterpvp:placed_model", "sign")),
                marker(Map.of())))).build();
        Files.write(Files.createDirectories(folder().resolve("entities")).resolve("r.0.-1.mca"), Worlds.region(7, 2, Worlds.pack(chunk)));
    }

    private static CompoundBinaryTag marker(Map<String, String> data) {
        final CompoundBinaryTag.Builder values = CompoundBinaryTag.builder();
        data.forEach(values::putString);
        return CompoundBinaryTag.builder().putString("id", "minecraft:marker").put("BukkitValues", values.build()).build();
    }

    private void publishModels(String group, String... names) throws IOException {
        final Path folder = assets.publish(group, AssetVersion.MODEL, null);
        for (String name : names) {
            Files.createFile(folder.resolve(name + ".bbmodel"));
        }
        // What is live is read again around a publish, and after a minute otherwise
        tell(new PublishBuild("New spawn", null));
    }

    @Test
    @DisplayName("a build with a model that isn't published can't be published, and the mod is told which")
    void unpublishedModel() throws IOException {
        publishModels("props/street", "Lamp", "Sign");
        placeModels();
        tell(new Press(Press.PUBLISH));
        assertEquals(List.of(new MissingModel("old_lamp", MissingModel.UNPUBLISHED)), ((PublishOptions) sent.getLast()).getMissingModels());

        // The game shows the model of a prop from its datapoint
        DatapointFiles.write(folder(), List.of(
                datapoint("prop", "id:1", "Model: dock lamp", "skin:sign"), datapoint("prop", "skin:unseen"), datapoint("note", "model:unread")));
        tell(new Press(Press.PUBLISH));
        assertEquals(List.of("dock lamp", "old_lamp"), ((PublishOptions) sent.getLast()).getMissingModels().stream().map(MissingModel::getName).toList());

        final int versions = assets.versions.size();
        tell(new PublishBuild("New spawn", null));
        assertEquals("buildserver.publish.model-unpublished", lastMessage());
        assertEquals(versions, assets.versions.size());
    }

    private static Region datapoint(String name, String... tags) {
        return new PerspectiveRegion(name, new Location(null, 0, 64, 0), RegionOptions.builder().tags(Set.of(tags)).build());
    }

    @Test
    @DisplayName("a published build says which groups of models it needs, and a build made from it doesn't")
    void namesModelGroups() throws IOException {
        publishModels("props/street", "Lamp", "Sign");
        publishModels("props/old", "old_lamp", "sign");
        placeModels();
        Files.writeString(folder().resolve("dataPoints.json"), SPAWN_DATAPOINTS);
        tell(new PublishBuild("New spawn", "Spawn"));
        assertEquals("buildserver.publish.live", lastMessage());
        assertEquals("[\"props/old\",\"props/street\"]", Files.readString(assets.newest().resolve("placed-models.json")));

        Folders.delete(folder().resolve("entities"));
        tell(new PublishBuild("New spawn", "Spawn"));
        assertEquals("[]", Files.readString(assets.newest().resolve("placed-models.json")));
    }

    @Test
    @DisplayName("a build with a model that the resource pack lacks can't be published")
    void modelNotInPack() throws Exception {
        publishModels("props/street", "lamp", "old_lamp", "sign");
        placeModels();
        final ByteArrayOutputStream pack = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(pack)) {
            zip.putNextEntry(new ZipEntry("assets/golem/models.json"));
            zip.write("{\"models\": {\"lamp\": {}, \"old_lamp\": {}}}".getBytes(StandardCharsets.UTF_8));
        }
        final HttpServer http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        final String address = "http://localhost:" + http.getAddress().getPort();
        answer(http, "/manifest.json", ("{\"packs\": [{\"name\": \"core\"}, {\"name\": \"models\", \"url\": \"" + address + "/models.zip\"}]}").getBytes(StandardCharsets.UTF_8));
        answer(http, "/models.zip", pack.toByteArray());
        http.start();
        try {
            plugin.getConfig().set("pack-manifest", address + "/manifest.json");
            tell(new Press(Press.PUBLISH));
            for (int wait = 0; wait < 100 && sent.isEmpty(); wait++) {
                Thread.sleep(50);
                server.getScheduler().performOneTick();
            }
            assertEquals(List.of(new MissingModel("sign", MissingModel.NOT_IN_PACK)), ((PublishOptions) sent.getLast()).getMissingModels());
        } finally {
            http.stop(0);
        }
    }

    private static void answer(HttpServer http, String path, byte[] body) {
        http.createContext(path, request -> {
            request.sendResponseHeaders(200, body.length);
            request.getResponseBody().write(body);
            request.close();
        });
    }
}
