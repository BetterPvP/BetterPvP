package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.entity.TeleportFlag;
import dev.brauw.mapper.region.PathRegion;
import dev.brauw.mapper.region.Region;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.FindBuilds;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.buildmod.protocol.PublishBuild;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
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

    private static final String SPAWN_DATAPOINTS = "[{'@ctype': 'PerspectiveRegion', 'name': 'ship_arrive'}, {'@ctype': 'PerspectiveRegion', 'name': 'Ship_Berth'}]";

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
        server.getScheduler().performTicks(30);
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
        assertEquals(new BuildPage.Build("New spawn", List.of(), false, true), listed("New spawn"));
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
        assertEquals(new BuildPage.Build("New spawn", List.of("Mira"), false, true), listed("New spawn"));
    }

    @Test
    @DisplayName("the mod is told what each place needs, and a build without it is refused")
    void needsDatapoints() throws IOException {
        Files.writeString(folder().resolve("dataPoints.json"), "[{'@ctype': 'PerspectiveRegion', 'name': 'ship_arrive'}, {'@ctype': 'PointRegion', 'name': 'ship_berth'}]");
        tell(new Press(Press.PUBLISH));
        final PublishOptions options = (PublishOptions) sent.getLast();
        assertEquals("New spawn", options.getBuild());
        assertEquals(new PublishOptions.Place("Spawn", "Spawn", List.of(new PublishOptions.Datapoint("ship_arrive", true),
                new PublishOptions.Datapoint("ship_berth", false))), options.getPlaces().getFirst());

        tell(new PublishBuild("New spawn", "Spawn"));
        assertEquals("buildserver.publish.missing", lastMessage());
        assertEquals(1, assets.versions.size());
    }

    @Test
    @DisplayName("a datapoint that lacks what the game needs from it stops the build from going live")
    void needsProperties() throws IOException {
        final Region route = new PathRegion("npc_route", List.of(mira.getLocation(), mira.getLocation()));
        MapperFiles.write(mira.getWorld(), List.of(route));
        tell(new PublishBuild("New spawn", null));
        assertEquals("buildserver.publish.incomplete", lastMessage());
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
}
