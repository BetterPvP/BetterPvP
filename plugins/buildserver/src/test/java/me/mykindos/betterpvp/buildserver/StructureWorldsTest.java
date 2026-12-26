package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.brauw.mapper.export.JsonExportStrategy;
import dev.brauw.mapper.export.model.RegionCollection;
import dev.brauw.mapper.region.PerspectiveRegion;
import dev.brauw.mapper.region.Region;
import io.papermc.paper.entity.TeleportFlag;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.CreatePlot;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.EnterStructure;
import me.mykindos.betterpvp.buildmod.protocol.FindChoices;
import me.mykindos.betterpvp.buildmod.protocol.FindStructureBlocks;
import me.mykindos.betterpvp.buildmod.protocol.FindStructures;
import me.mykindos.betterpvp.buildmod.protocol.MissingModel;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.buildmod.protocol.PublishStructures;
import me.mykindos.betterpvp.buildmod.protocol.ResizePlot;
import me.mykindos.betterpvp.buildmod.protocol.StructureBlocks;
import me.mykindos.betterpvp.buildmod.protocol.Structures;
import me.mykindos.betterpvp.placedmodel.PlacedModel;
import me.mykindos.betterpvp.structure.CapturedRegion;
import me.mykindos.betterpvp.structure.Schematic;
import me.mykindos.betterpvp.structure.StructureAnchor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Marker;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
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
    private final List<Object> sent = new ArrayList<>();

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
        sent.clear();
        server.getMessenger().dispatchIncomingMessage(mira, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
        settle();
    }

    /** Some of the work happens beside the main thread. */
    private void settle() {
        for (int round = 0; round < 60; round++) {
            ForkJoinPool.commonPool().awaitQuiescence(5, TimeUnit.SECONDS);
            server.getScheduler().performOneTick();
        }
    }

    private List<Structures.Structure> list() {
        tell(new FindStructures());
        return ((Structures) sent.getLast()).getStructures();
    }

    private Map<String, String> states() {
        return list().stream().collect(Collectors.toMap(Structures.Structure::getName, Structures.Structure::getState));
    }

    private Block blockOf(String structure) {
        final Plot plot = plots().get(structure);
        return mira.getWorld().getBlockAt(plot.getMaxX(), plot.getMaxY(), plot.getMaxZ());
    }

    private String lastMessage() {
        String key = null;
        for (Component message = mira.nextComponentMessage(); message != null; message = mira.nextComponentMessage()) {
            key = ((TranslatableComponent) message).key();
        }
        return key;
    }

    private Map<String, Plot> plots() {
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
    @DisplayName("what is published from somewhere else later gets a plot, or replaces the plot that has no changes")
    void later() throws IOException {
        tell(new EnterBuild(SET));
        final Map<String, Plot> before = plots();
        blockOf("camps/great_hall_2").setType(Material.DIAMOND_BLOCK);
        publish("camps/barracks", Map.of("barracks_1", 7, "barracks_2", 30));
        publish("camps/great_hall", Map.of("great_hall_1", 2, "great_hall_2", 4));
        mira.teleport(server.getWorlds().getFirst().getSpawnLocation());
        tell(new EnterBuild(SET));
        final Map<String, Plot> after = plots();
        assertEquals(before.size() + 1, after.size());

        assertEquals(before.get("camps/great_hall_2").getMaxX(), after.get("camps/great_hall_2").getMaxX());
        assertEquals(Structures.Structure.CHANGED, states().get("Great Hall 2"));
        blockOf("camps/great_hall_2").setType(Material.GOLD_BLOCK);
        assertEquals(Structures.Structure.CHANGED, states().get("Great Hall 2"), "another one is live");

        final Plot larger = after.get("camps/barracks_1");
        assertEquals(before.get("camps/barracks_1").getMinX(), larger.getMinX());
        assertEquals(7, larger.getMaxX() - larger.getMinX() + 1);
        assertEquals(Structures.Structure.PUBLISHED, states().get("Barracks 1"));
        final Plot smaller = after.get("camps/great_hall_1");
        assertEquals(Material.AIR, mira.getWorld().getType(smaller.getMaxX() + 1, StructureWorlds.GROUND, smaller.getMinZ()));
        assertEquals(1, MapperFiles.allDatapoints(mira.getWorld()).stream().filter(datapoint -> datapoint.getName().equals("door_of_great_hall_1")).count());

        final Plot added = after.get("camps/barracks_2");
        assertEquals(larger.getMinZ(), added.getMinZ());
        assertTrue(after.values().stream().noneMatch(other -> other != added && other.isNear(added, Plots.GAP)));
    }

    @Test
    @DisplayName("a new version replaces the only plot that has datapoints")
    void onlyDatapoints() throws IOException {
        tell(new EnterBuild(SET));
        final World world = mira.getWorld();
        for (Plot plot : plots().values()) {
            if (!plot.getStructure().equals("camps/barracks_1")) {
                MapperFiles.removeDatapoints(world, plot);
            }
        }
        publish("camps/barracks", Map.of("barracks_1", 7));
        mira.teleport(server.getWorlds().getFirst().getSpawnLocation());
        tell(new EnterBuild(SET));
        final Plot barracks = plots().get("camps/barracks_1");
        assertEquals(7, barracks.getMaxX() - barracks.getMinX() + 1);
        assertEquals(2, MapperFiles.allDatapoints(world).size());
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

    @Test
    @DisplayName("the mod gets the structures row by row, and a click goes to the front of the plot")
    void lists() {
        tell(new EnterBuild(SET));
        assertEquals(List.of(Press.STRUCTURES, Press.BUILDS, Press.UPLOADS, Press.PUBLISH, Press.LEAVE),
                ((Buttons) sent.get(sent.size() - 2)).getButtons().stream().map(Buttons.Button::getAction).toList());

        final List<Structures.Structure> list = list();
        assertEquals(List.of("Barracks 1", "Great Hall 1", "Great Hall 2", "Great Hall 10", "Camp Ledger", "Great Bell"),
                list.stream().map(Structures.Structure::getName).toList());
        assertEquals(List.of("Barracks", "Great Hall", "Great Hall", "Great Hall", "Upgrades", "Upgrades"),
                list.stream().map(Structures.Structure::getRow).toList());
        assertEquals(Set.of(Structures.Structure.PUBLISHED), Set.copyOf(states().values()));

        final Plot hall = plots().get("camps/great_hall_2");
        tell(new EnterStructure("camps/great_hall_2"));
        assertEquals(new Location(mira.getWorld(), hall.getMinX() + 2.5, StructureWorlds.GROUND, hall.getMinZ() - 4, 0, 0), mira.getLocation());
    }

    @Test
    @DisplayName("a plot without changes gives the structure it was made from")
    void readsBack() throws IOException {
        tell(new EnterBuild(SET));
        final Schematic before;
        try (InputStream in = Files.newInputStream(assetFolder.resolve("version-0/great_hall_2.structure"))) {
            before = new TextFormat().read(in);
        }
        final CompletableFuture<PlotContent> reading = new PlotReader().read(mira.getWorld(), plots().get("camps/great_hall_2"), MapperFiles.allDatapoints(mira.getWorld()));
        settle();
        final PlotContent content = reading.join();
        final Schematic after = content.getSchematic();
        assertTrue(content.isAnchored());
        assertEquals(Set.copyOf(before.getBlocks()), Set.copyOf(after.getBlocks()));
        assertEquals(before.blockCount(), after.blockCount());
        assertEquals(Set.copyOf(before.getRegions()), Set.copyOf(after.getRegions()));
        assertEquals(List.of(before.getWidth(), before.getHeight(), before.getLength(), before.getAnchorX(), before.getAnchorY(), before.getAnchorZ(), before.getAnchorYaw()),
                List.of(after.getWidth(), after.getHeight(), after.getLength(), after.getAnchorX(), after.getAnchorY(), after.getAnchorZ(), after.getAnchorYaw()));
    }

    @Test
    @DisplayName("the models on a plot are published with it, and come back on the plot when another version is live")
    void models() throws IOException {
        Files.createFile(assets.publish("props/street", AssetVersion.MODEL, null).resolve("lamp.bbmodel"));
        restart();
        tell(new EnterBuild(SET));
        final Plot plot = plots().get("camps/barracks_1");
        final PlacedModel lamp = PlacedModel.builder().model("lamp").size(1.5F).color("red").build();
        final World world = mira.getWorld();
        lamp.place(new Location(world, plot.getMinX() + 1.25, plot.getMaxY() + 1, plot.getMinZ() + 0.5, 90, 0));
        lamp.place(new Location(world, plot.getMaxX() + 1, plot.getMaxY(), plot.getMaxZ() + 1));
        lamp.place(new Location(world, plot.getMinX() + 1.25, plot.getMaxY() + 3, plot.getMinZ() + 0.5));
        assertEquals(Structures.Structure.CHANGED, states().get("Barracks 1"));
        tell(new PublishStructures());
        final Schematic published;
        try (InputStream in = Files.newInputStream(assets.newest().resolve("barracks_1.structure"))) {
            published = new TextFormat().read(in);
        }
        assertEquals("[\"props/street\"]", Files.readString(assets.newest().resolve("barracks_1.placed-models.json")));
        final List<CapturedRegion> models = published.getRegions().stream().filter(datapoint -> datapoint.getName().equals(PlacedModel.DATAPOINT)).toList();
        assertEquals(2, models.size(), "one on top and one on an outer edge, but not the one above");
        assertEquals(lamp, PlacedModel.ofTags(models.getFirst().getTags()).orElseThrow());

        final Path later = assets.publish("camps/barracks", AssetVersion.STRUCTURE, null);
        try (OutputStream out = Files.newOutputStream(later.resolve("barracks_1.structure"))) {
            new TextFormat().write(out, new Schematic(published.getWidth(), published.getHeight() + 4, published.getLength(), published.getAnchorX(), published.getAnchorY(),
                    published.getAnchorZ(), published.getBlocks(), Stream.concat(published.getRegions().stream(), models.stream()).toList(), published.getAnchorYaw()));
        }
        mira.teleport(server.getWorlds().getFirst().getSpawnLocation());
        tell(new EnterBuild(SET));
        assertEquals(Structures.Structure.PUBLISHED, states().get("Barracks 1"));
        final List<Location> placed = mira.getWorld().getEntitiesByClass(Marker.class).stream().map(Entity::getLocation).toList();
        assertEquals(4, placed.size(), "those of the newer version, without the one that its taller plot covers");
        assertEquals(2, placed.stream().filter(new Location(world, plot.getMinX() + 1.25, plot.getMaxY() + 1, plot.getMinZ() + 0.5, 90, 0)::equals).count());
        assertEquals(12, MapperFiles.allDatapoints(mira.getWorld()).size());
    }

    @Test
    @DisplayName("a structure with a model that isn't published can't be published")
    void missingModel() {
        tell(new EnterBuild(SET));
        final Plot plot = plots().get("camps/barracks_1");
        final int versions = assets.versions.size();
        PlacedModel.builder().model("lamp").build().place(new Location(mira.getWorld(), plot.getMinX(), plot.getMinY(), plot.getMinZ()));
        final Structures.Structure barracks = list().stream().filter(structure -> structure.getName().equals("Barracks 1")).findAny().orElseThrow();
        assertEquals(Structures.Structure.NO_MODEL, barracks.getState());
        assertEquals(new MissingModel("lamp", MissingModel.UNPUBLISHED), barracks.getMissingModel());
        tell(new PublishStructures());
        assertEquals("buildserver.publish.model-unpublished", lastMessage());
        assertEquals(versions, assets.versions.size());
    }

    @Test
    @DisplayName("WorldEdit copies models without being asked to")
    void worldEdit() {
        assertEquals("//copy -e", typed("//copy"));
        assertEquals("//stack -e 3 up", typed("//stack 3 up"));
        assertEquals("//paste -e -a", typed("//paste -a"));
        assertEquals("//pa -e", typed("//pa"));
        assertEquals("//mv -e 5", typed("//mv 5"));
        assertEquals("//place -e", typed("//place"));
        assertEquals("//pos1", typed("//pos1"));
        assertEquals("//paste -ae", typed("//paste -ae"));
        assertEquals("//pastebin copy", typed("//pastebin copy"));
        assertEquals("/leave", typed("/leave"));
    }

    private String typed(String command) {
        final PlayerCommandPreprocessEvent event = new PlayerCommandPreprocessEvent(mira, command, new HashSet<>());
        server.getPluginManager().callEvent(event);
        return event.getMessage();
    }

    @Test
    @DisplayName("only what changed is published, and the other stages of the building stay in its new version")
    void publishesChanges() throws IOException {
        tell(new EnterBuild(SET));
        tell(new PublishStructures());
        assertEquals("buildserver.publish.no-changes", lastMessage());
        assertEquals(5, assets.versions.size());

        blockOf("camps/great_hall_2").setType(Material.DIAMOND_BLOCK);
        assertEquals(Structures.Structure.CHANGED, states().get("Great Hall 2"));
        tell(new PublishStructures());
        assertEquals("buildserver.publish.structures", lastMessage());
        assertEquals(6, assets.versions.size());
        final AssetVersion version = assets.versions.getLast();
        assertEquals(List.of("camps/great_hall", AssetVersion.STRUCTURE, SET, "Mira"), List.of(version.getAsset(), version.getType(), version.getBuild(), assets.authors.getLast()));
        assertEquals(-1, Files.mismatch(assetFolder.resolve("version-0/great_hall_1.structure"), assets.newest().resolve("great_hall_1.structure")));
        assertTrue(Files.readString(assets.newest().resolve("great_hall_2.structure")).contains("diamond_block"));
        assertEquals(Set.of(Structures.Structure.PUBLISHED), Set.copyOf(states().values()));

        // The store has the build with what was published, also when the server is killed right after
        final Map<String, Plot> published = plots();
        MockBukkit.unmock();
        start();
        tell(new EnterBuild(SET));
        assertEquals(published, plots());
    }

    /** What publishing says when the plot of the barracks has these datapoints besides its anchor. */
    private String publishBarracks(String... datapoints) throws IOException {
        final World world = mira.getWorld();
        final Plot plot = plots().get("camps/barracks_1");
        final List<Region> all = MapperFiles.allDatapoints(world);
        final List<Region> before = new ArrayList<>(PlotReader.inside(world, plot, all));
        before.remove(before.stream().filter(datapoint -> datapoint.getName().equals(StructureAnchor.POINT)).findFirst().orElseThrow());
        all.removeAll(before);
        Stream.of(datapoints).map(name -> new PerspectiveRegion(name, new Location(world, plot.getMinX(), plot.getMinY(), plot.getMinZ()))).forEach(all::add);
        MapperFiles.write(world, all);
        lastMessage();
        tell(new PublishStructures());
        mira.nextComponentMessage();
        return PlainTextComponentSerializer.plainText().serialize(GlobalTranslator.render(mira.nextComponentMessage(), Locale.ENGLISH));
    }

    @Test
    @DisplayName("a structure with a datapoint that can't work is left out, and a ship can do without a boarding point or a helm")
    void checksDatapoints() throws IOException {
        tell(new EnterBuild(SET));
        final Plot plot = plots().get("camps/barracks_1");
        final String corner = " at " + plot.getMinX() + " " + plot.getMinY() + " " + plot.getMinZ() + ". ";
        final String refused = "Barracks 1 can't be published because of the ";
        assertEquals(refused + "Structure anchor" + corner + "A structure can only have one Structure anchor", publishBarracks("structure_anchor"));
        assertEquals(refused + "Boarding point" + corner + "A structure can only have one Boarding point", publishBarracks("ship_board", "ship_board"));
        assertEquals(refused + "Ship helm" + corner + "A structure can only have one Ship helm", publishBarracks("ship_helm", "ship_helm"));
        assertEquals(refused + "Navigator" + corner + "Ship berth is missing", publishBarracks("npc_navigator"));
        assertEquals(5, assets.versions.size());

        blockOf("camps/great_hall_1").setType(Material.DIAMOND_BLOCK);
        final String published = "Structures published: 1. They go live when the servers restart";
        assertEquals(refused + "Navigator" + corner + "Ship berth is missing\n" + published, publishBarracks("npc_navigator"));
        assertEquals("camps/great_hall", assets.versions.getLast().getAsset());

        assertEquals("Barracks 1 is a ship without this datapoint: Ship helm\n" + published, publishBarracks("ship_board"));
        assertEquals("Barracks 1 is a ship without this datapoint: Boarding point\n" + published, publishBarracks("ship_helm"));
        assertEquals(published, publishBarracks("ship_board", "ship_helm"));
        assertEquals(published, publishBarracks());
    }

    @Test
    @DisplayName("files that a killed server left are not published")
    void leftovers() throws IOException {
        tell(new EnterBuild(SET));
        final Path left = server.getPluginManager().getPlugin("BuildServer").getDataPath().resolve("publish/changed")
                .resolve(BuildNames.encode("camps/great_hall")).resolve("great_hall_2.structure");
        Files.createDirectories(left.getParent());
        Files.writeString(left, "left");
        blockOf("camps/great_hall_1").setType(Material.DIAMOND_BLOCK);
        tell(new PublishStructures());
        assertEquals(-1, Files.mismatch(assetFolder.resolve("version-0/great_hall_2.structure"), assets.newest().resolve("great_hall_2.structure")));
    }

    @Test
    @DisplayName("a structure without an anchor is not published, and the list says so")
    void withoutAnchor() throws IOException {
        tell(new EnterBuild(SET));
        final Plot bell = plots().get("camps/upgrades/great_bell");
        final Path file = mira.getWorld().getWorldPath().resolve("dataPoints.json");
        final RegionCollection datapoints = new JsonExportStrategy().read(file.toFile());
        datapoints.removeIf(datapoint -> datapoint.getName().equals(StructureAnchor.POINT)
                && ((PerspectiveRegion) datapoint).getLocation().getBlockX() == bell.getMinX() && ((PerspectiveRegion) datapoint).getLocation().getBlockZ() == bell.getMinZ());
        new JsonExportStrategy().export(datapoints, file.toFile());
        blockOf("camps/upgrades/great_bell").setType(Material.BELL);

        assertEquals(Structures.Structure.NO_ANCHOR, states().get("Great Bell"));
        tell(new PublishStructures());
        assertEquals("buildserver.publish.no-changes", lastMessage());
        assertEquals(5, assets.versions.size());
    }

    @Test
    @DisplayName("a publish that fails says so, and the structure still counts as changed")
    void failedPublish() {
        tell(new EnterBuild(SET));
        blockOf("camps/barracks_1").setType(Material.DIAMOND_BLOCK);
        assets.down = true;
        tell(new PublishStructures());
        assertEquals("buildserver.publish.failed", lastMessage());
        assets.down = false;
        assertEquals(Structures.Structure.CHANGED, states().get("Barracks 1"));
        tell(new PublishStructures());
        assertEquals("buildserver.publish.structures", lastMessage());
    }

    @Test
    @DisplayName("a new plot stands in the row of its building, and is published in the building's asset once it has an anchor")
    void newPlot() throws IOException {
        tell(new EnterBuild(SET));
        assertEquals(List.of("Buildings", "Upgrades"), ((Structures) sent.stream().filter(Structures.class::isInstance).findFirst().orElseThrow()).getGroups());
        tell(new CreatePlot("Great Hall 3", "Buildings"));
        final Plot hall = plots().get("camps/great_hall_3");
        assertEquals(plots().get("camps/great_hall_1").getMinZ(), hall.getMinZ());
        assertEquals(StructureWorlds.GROUND, hall.getMinY());
        assertEquals(hall.getMinZ() - 4, mira.getLocation().getBlockZ());
        assertEquals(Structures.Structure.NO_ANCHOR, states().get("Great Hall 3"));

        MapperFiles.addDatapoints(mira.getWorld(), List.of(new PerspectiveRegion(StructureAnchor.POINT,
                new Location(mira.getWorld(), hall.getMinX() + 2, hall.getMinY(), hall.getMinZ() + 2))));
        assertEquals(Structures.Structure.NEW, states().get("Great Hall 3"));
        tell(new PublishStructures());
        assertEquals("camps/great_hall", assets.versions.getLast().getAsset());
        assertTrue(Files.exists(assets.newest().resolve("great_hall_3.structure")));
        assertTrue(Files.exists(assets.newest().resolve("great_hall_1.structure")));
        tell(new FindChoices("ship_berth", "structure", "great_hall_3"));
        assertEquals(List.of("camps/great_hall_3"), ((Choices) sent.getLast()).getValues());

        tell(new CreatePlot("Tower", "Buildings"));
        assertEquals("camps/tower", plots().get("camps/tower_1").getAsset());
        tell(new CreatePlot("War Drum", "Upgrades"));
        assertEquals("camps/upgrades/war_drum", plots().get("camps/upgrades/war_drum").getAsset());
    }

    @Test
    @DisplayName("the mod gets the blocks of a structure that game servers have, which are loaded from the asset store once")
    void previews() throws IOException {
        Files.writeString(assetFolder.resolve(assets.versions.getFirst().getId()).resolve("great_hall_3.structure"), "broken");
        tell(new EnterBuild(SET));
        final int loaded = assets.loaded.size();
        sent.clear();
        tell(new FindStructureBlocks("camps/great_hall_2"));
        final StructureBlocks blocks = (StructureBlocks) sent.getLast();
        assertEquals(new StructureBlocks("camps/great_hall_2", 5, 6, 5, 0, 1, 0, 90, List.of("minecraft:stone", "minecraft:gold_block"), blocks.getBlocks()), blocks);
        final short[] unpacked = blocks.unpack().orElseThrow();
        assertEquals(List.of(5 * 6 * 5, 1, 1, 2, 2), List.of(unpacked.length, (int) unpacked[0], (int) unpacked[24], (int) unpacked[25], (int) unpacked[149]));

        tell(new FindStructureBlocks("camps/great_hall_1"));
        assertEquals("camps/great_hall_1", ((StructureBlocks) sent.getLast()).getStructure());
        assertEquals(loaded + 1, assets.loaded.size());

        sent.clear();
        tell(new FindStructureBlocks("camps/great_hall_3"));
        assertEquals(loaded + 1, assets.loaded.size());
        tell(new FindStructureBlocks("camps/nothing_1"));
        tell(new FindStructureBlocks(null));
        assertEquals(List.of(), sent);
    }

    @Test
    @DisplayName("a new plot needs a name that files can have and that is free")
    void newPlotNames() throws IOException {
        tell(new EnterBuild(SET));
        lastMessage();
        tell(new CreatePlot("../tower", "Buildings"));
        assertEquals("buildserver.plot.name", lastMessage());
        tell(new CreatePlot("barracks", "Buildings"));
        assertEquals("buildserver.plot.taken", lastMessage());
        tell(new CreatePlot("Tower", "Ships"));
        assertNull(lastMessage());
        assertEquals(6, plots().size());
    }

    @Test
    @DisplayName("a side of a plot moves until another plot is near, and that counts as a change")
    void resizes() throws IOException {
        tell(new EnterBuild(SET));
        final Plot before = plots().get("camps/great_hall_1");
        for (ResizePlot.Side side : ResizePlot.Side.values()) {
            tell(new ResizePlot("camps/great_hall_1", side, 2));
        }
        final Plot after = plots().get("camps/great_hall_1");
        assertEquals(List.of(before.getMinX() - 2, before.getMinY() - 2, before.getMinZ() - 2, before.getMaxX() + 2, before.getMaxY() + 2, before.getMaxZ() + 2),
                List.of(after.getMinX(), after.getMinY(), after.getMinZ(), after.getMaxX(), after.getMaxY(), after.getMaxZ()));
        assertEquals(Structures.Structure.CHANGED, states().get("Great Hall 1"));

        lastMessage();
        tell(new ResizePlot("camps/great_hall_1", ResizePlot.Side.EAST, 6));
        assertEquals("buildserver.plot.near", lastMessage());
        tell(new ResizePlot("camps/great_hall_1", ResizePlot.Side.UP, 128));
        assertEquals("buildserver.plot.size", lastMessage());
        tell(new ResizePlot("camps/great_hall_1", ResizePlot.Side.UP, -100));
        assertEquals("buildserver.plot.size", lastMessage());
        assertEquals(after, plots().get("camps/great_hall_1"));

        final Plots plots = Plots.read(mira.getWorld());
        plots.getPlots().add(new Plot("camps/wall_1", "camps/wall", 0, 64, 1000, 149, 64, 1000, null, null));
        plots.write(mira.getWorld());
        tell(new ResizePlot("camps/wall_1", ResizePlot.Side.EAST, -10));
        assertEquals(139, plots().get("camps/wall_1").getMaxX(), "one that is too large can shrink");
    }
}
