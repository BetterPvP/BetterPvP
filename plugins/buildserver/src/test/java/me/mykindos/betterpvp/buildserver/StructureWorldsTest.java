package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.brauw.mapper.export.JsonExportStrategy;
import dev.brauw.mapper.region.PerspectiveRegion;
import dev.brauw.mapper.region.Region;
import io.papermc.paper.entity.TeleportFlag;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.structure.CapturedRegion;
import me.mykindos.betterpvp.structure.Schematic;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

@DisplayName("Structures that are built together")
class StructureWorldsTest {

    private static final String SET = "Camp structures";

    @TempDir
    private Path storeFolder;
    @TempDir
    private Path assetFolder;
    @TempDir
    private Path machines;
    private int machine;
    private FolderAssets assets;
    private ServerMock server;
    private PlayerMock mira;

    @BeforeEach
    void boot() throws IOException {
        assets = new FolderAssets(assetFolder);
        start();
        publish("camps/great_hall", Map.of("great_hall_1", 3, "great_hall_2", 5, "great_hall_10", 4));
        publish("camps/barracks", Map.of("barracks_1", 3));
        publish("camps/upgrades/great_bell", Map.of("great_bell", 1));
        publish("camps/upgrades/camp_ledger", Map.of("camp_ledger", 1));
        publish("ship1", Map.of("ship1", 9));
        restart();
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    /** A server on a machine that has nothing on its disk yet. */
    private void start() {
        final Path disk = machines.resolve("machine-" + machine++);
        server = MockBukkit.mock(new ServerMock() {
            @Override
            public World createWorld(WorldCreator creator) {
                final WorldMock world = new BuildsTest.SavedWorld(creator, disk.resolve("dimensions")
                        .resolve(creator.key().getNamespace()).resolve(creator.key().getKey()));
                addWorld(world);
                return world;
            }
        });
        final BuildServerPlugin plugin = BuildsTest.StoredPlugin.load(new FolderStore(storeFolder), assets);
        mira = new PlayerMock(server, "Mira") {
            @Override
            public CompletableFuture<Boolean> teleportAsync(Location location, PlayerTeleportEvent.TeleportCause cause, TeleportFlag... flags) {
                return CompletableFuture.completedFuture(teleport(location, cause));
            }
        };
        mira.addAttachment(plugin, Builders.PERMISSION, true);
        server.addPlayer(mira);
    }

    /** A server reads what is published when it starts. */
    private void restart() {
        server.getPluginManager().disablePlugin(server.getPluginManager().getPlugin("BuildServer"));
        MockBukkit.unmock();
        start();
    }

    /** Cubes of gold on a layer of stone. The anchor is above the stone, and a datapoint in the first block of the cube. */
    private void publish(String asset, Map<String, Integer> sizes) throws IOException {
        final Path folder = assets.publish(asset, AssetVersion.STRUCTURE, null);
        for (Map.Entry<String, Integer> structure : sizes.entrySet()) {
            final int size = structure.getValue();
            final List<Schematic.PlacedBlock> blocks = new ArrayList<>();
            for (int x = 0; x < size; x++) {
                for (int y = 0; y <= size; y++) {
                    for (int z = 0; z < size; z++) {
                        blocks.add(new Schematic.PlacedBlock(x, y, z, (y == 0 ? Material.STONE : Material.GOLD_BLOCK).createBlockData()));
                    }
                }
            }
            final Location anchor = new Location(null, 0, 1, 0, 90, 0);
            final List<CapturedRegion> datapoints = List.of(
                    CapturedRegion.capture(new PerspectiveRegion("structure_anchor", anchor), anchor),
                    CapturedRegion.capture(new PerspectiveRegion("door_of_" + structure.getKey(), new Location(null, 0.5, 1, 0.25, 45, 10)), anchor));
            try (OutputStream out = Files.newOutputStream(folder.resolve(structure.getKey() + ".structure"))) {
                new TextFormat().write(out, new Schematic(size, size + 1, size, 0, 1, 0, blocks, datapoints, 90));
            }
        }
    }

    private void tell(Object message) {
        server.getMessenger().dispatchIncomingMessage(mira, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
        server.getScheduler().performTicks(60);
    }

    private Map<String, Plot> plots() throws IOException {
        return Plots.read(mira.getWorld()).getPlots().stream().collect(Collectors.toMap(Plot::getStructure, Function.identity()));
    }

    @Test
    @DisplayName("every existing structure of the set gets a plot of its own, with its blocks and datapoints")
    void plotsForAll() throws IOException {
        tell(new EnterBuild(SET));
        final World world = mira.getWorld();
        assertEquals(BuildNames.world(SET), world.getKey());
        final Map<String, Plot> plots = plots();
        assertEquals(Set.of("camps/great_hall_1", "camps/great_hall_2", "camps/great_hall_10", "camps/barracks_1",
                "camps/upgrades/great_bell", "camps/upgrades/camp_ledger"), plots.keySet());
        for (Plot plot : plots.values()) {
            assertEquals(Material.STONE, world.getType(plot.getMinX(), plot.getMinY(), plot.getMinZ()));
            assertEquals(Material.GOLD_BLOCK, world.getType(plot.getMaxX(), plot.getMaxY(), plot.getMaxZ()));
            assertEquals(StructureWorlds.GROUND - 1, plot.getMinY(), "the anchor stands on the ground");
            assertTrue(plots.values().stream().noneMatch(other -> other != plot && other.isNear(plot, Plots.GAP)), "too close: " + plot);
        }
        final List<Region> datapoints = new JsonExportStrategy().read(world.getWorldPath().resolve("dataPoints.json").toFile());
        assertEquals(2 * plots.size(), datapoints.size());
        final Plot hall = plots.get("camps/great_hall_2");
        final Location door = datapoints.stream().filter(datapoint -> datapoint.getName().equals("door_of_great_hall_2"))
                .map(datapoint -> ((PerspectiveRegion) datapoint).getLocation()).findAny().orElseThrow();
        assertEquals(new Location(door.getWorld(), hall.getMinX() + 0.5, StructureWorlds.GROUND, hall.getMinZ() + 0.25, 45, 10), door);
    }

    @Test
    @DisplayName("the stages of a building stand in a row in order, and the upgrades share one")
    void rows() throws IOException {
        tell(new EnterBuild(SET));
        final Map<String, Plot> plots = plots();
        final Plot first = plots.get("camps/great_hall_1");
        final Plot second = plots.get("camps/great_hall_2");
        final Plot tenth = plots.get("camps/great_hall_10");
        assertEquals(List.of(first.getMinZ(), first.getMinZ()), List.of(second.getMinZ(), tenth.getMinZ()));
        assertTrue(first.getMaxX() < second.getMinX() && second.getMaxX() < tenth.getMinX());
        assertEquals(plots.get("camps/upgrades/great_bell").getMinZ(), plots.get("camps/upgrades/camp_ledger").getMinZ());
        assertEquals(3, plots.values().stream().map(Plot::getMinZ).distinct().count());
    }

    @Test
    @DisplayName("a structure that is published later gets a plot, and those that have one stay as they are")
    void later() throws IOException {
        tell(new EnterBuild(SET));
        final Map<String, Plot> before = plots();
        publish("camps/barracks", Map.of("barracks_1", 7, "barracks_2", 30));
        restart();
        tell(new EnterBuild(SET));
        final Map<String, Plot> after = plots();
        assertEquals(before.get("camps/barracks_1"), after.get("camps/barracks_1"));
        assertEquals(before.size() + 1, after.size());
        final Plot added = after.get("camps/barracks_2");
        assertEquals(before.get("camps/barracks_1").getMinZ(), added.getMinZ());
        assertTrue(before.values().stream().noneMatch(other -> other.isNear(added, Plots.GAP)));
    }

    @Test
    @DisplayName("a file that can't be read leaves out its asset until the next time, and the others still get their plots")
    void broken() throws IOException {
        final Path folder = assets.publish("camps/dock", AssetVersion.STRUCTURE, null);
        Files.writeString(folder.resolve("dock_1.structure"), "broken");
        restart();
        tell(new EnterBuild(SET));
        assertEquals(6, plots().size());

        Files.delete(folder.resolve("dock_1.structure"));
        Files.copy(assetFolder.resolve("version-1/barracks_1.structure"), folder.resolve("dock_1.structure"));
        restart();
        tell(new EnterBuild(SET));
        assertEquals(7, plots().size());
    }

    @Test
    @DisplayName("what is published while the world is loaded gets a plot once someone enters it empty, also when the store was down")
    void reopened() throws IOException {
        final World lobby = mira.getWorld();
        assets.down = true;
        restart();
        tell(new EnterBuild(SET));
        assertEquals(0, plots().size());

        assets.down = false;
        tell(new EnterBuild(SET));
        assertEquals(0, plots().size(), "someone could be editing datapoints");

        mira.teleport(server.getWorld(lobby.getKey()).getSpawnLocation());
        tell(new EnterBuild(SET));
        assertEquals(6, plots().size());
    }

    @Test
    @DisplayName("a structure that can't be finished leaves nothing behind, and the datapoints file stays as it is")
    void unfinished() throws IOException {
        tell(new EnterBuild(SET));
        final World world = mira.getWorld();
        final Plot last = plots().get("camps/great_hall_10");
        final Path file = world.getWorldPath().resolve("dataPoints.json");
        final String whole = Files.readString(file);
        final String cutOff = whole.substring(0, whole.length() / 2);
        Files.writeString(file, cutOff);
        publish("camps/great_hall", Map.of("great_hall_11", 4));
        mira.teleport(server.getWorlds().getFirst().getSpawnLocation());
        tell(new EnterBuild(SET));
        assertEquals(6, plots().size());
        assertEquals(cutOff, Files.readString(file));
        assertEquals(Material.AIR, world.getType(last.getMaxX() + Plots.GAP + 1, StructureWorlds.GROUND, last.getMinZ()));

        Files.writeString(file, whole);
        mira.teleport(server.getWorlds().getFirst().getSpawnLocation());
        tell(new EnterBuild(SET));
        assertEquals(7, plots().size());
    }

    @Test
    @DisplayName("a new build can't take the name of a set, and can start as a copy of one that nobody has opened")
    void names() {
        final World lobby = mira.getWorld();
        tell(new CreateBuild(SET.toLowerCase(), null));
        assertEquals(lobby, mira.getWorld());
        tell(new CreateBuild("Try", SET));
        assertEquals(BuildNames.world("Try"), mira.getWorld().getKey());
    }
}
