package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.entity.TeleportFlag;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import me.mykindos.betterpvp.buildmod.protocol.DeleteUpload;
import me.mykindos.betterpvp.buildmod.protocol.FindBuilds;
import me.mykindos.betterpvp.buildmod.protocol.FindUploads;
import me.mykindos.betterpvp.buildmod.protocol.LoadUpload;
import me.mykindos.betterpvp.buildmod.protocol.OpenScreen;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.buildmod.protocol.StartUpload;
import me.mykindos.betterpvp.buildmod.protocol.UploadPart;
import me.mykindos.betterpvp.buildmod.protocol.UploadStatus;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import me.mykindos.betterpvp.buildmod.protocol.Visit;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

@DisplayName("Uploads")
class UploadsTest {

    @TempDir
    private Path storeFolder;
    @TempDir
    private Path disk;
    private final List<Object> sent = new ArrayList<>();
    private FolderStore store;
    private ServerMock server;
    private BuildServerPlugin plugin;
    @TempDir
    private Path assetFolder;
    private PlayerMock builder;

    @BeforeEach
    void boot() {
        store = new FolderStore(storeFolder);
        start();
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    private void start() {
        server = MockBukkit.mock(new ServerMock() {
            @Override
            public World createWorld(WorldCreator creator) {
                final WorldMock world = new BuildsTest.SavedWorld(creator, disk.resolve("dimensions")
                        .resolve(creator.key().getNamespace()).resolve(creator.key().getKey()));
                addWorld(world);
                return world;
            }
        });
        plugin = BuildsTest.StoredPlugin.load(store, new FolderAssets(assetFolder));
        builder = join("Mira", true);
    }

    private PlayerMock join(String name, boolean mayBuild) {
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
        // The mock leaves this out for creative players
        player.setAllowFlight(true);
        player.addAttachment(plugin, Builders.PERMISSION, mayBuild);
        player.addAttachment(plugin, Builders.LEAD_PERMISSION, mayBuild);
        server.addPlayer(player);
        return player;
    }

    private void tell(PlayerMock player, Object message) {
        server.getMessenger().dispatchIncomingMessage(player, BuildModCodec.CHANNEL, BuildModCodec.encode(message));
        server.getScheduler().performTicks(3);
    }

    private void part(PlayerMock player, int id, byte[] bytes) {
        server.getMessenger().dispatchIncomingMessage(player, UploadPart.CHANNEL, UploadPart.encode(id, bytes));
    }

    /** The answer to the last part of a file. */
    private UploadStatus upload(String name, byte[] file) {
        sent.clear();
        tell(builder, new StartUpload(1, name, file.length));
        for (int from = 0; from < file.length; from += UploadPart.MOST_BYTES) {
            part(builder, 1, Arrays.copyOfRange(file, from, Math.min(file.length, from + UploadPart.MOST_BYTES)));
        }
        return verdict();
    }

    private UploadStatus verdict() {
        for (int tries = 0; tries < 500; tries++) {
            server.getScheduler().performOneTick();
            if (sent.getLast() instanceof UploadStatus status
                    && (status.getState().equals(UploadStatus.DONE) || status.getState().equals(UploadStatus.REFUSED))) {
                return status;
            }
            sleep();
        }
        throw new AssertionError("No answer, only " + sent);
    }

    /** The checks run on a thread of their own. */
    private static void sleep() {
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<Uploads.Upload> list() {
        sent.clear();
        tell(builder, new FindUploads());
        return ((Uploads) sent.getLast()).getUploads();
    }

    /** Two command blocks, stone and air in a row, in the newest format. */
    private static CompoundBinaryTag ship(int version) {
        return CompoundBinaryTag.builder().put("Schematic", CompoundBinaryTag.builder()
                .putInt("Version", 3).putInt("DataVersion", version)
                .putShort("Width", (short) 4).putShort("Height", (short) 1).putShort("Length", (short) 1)
                .put("Blocks", CompoundBinaryTag.builder()
                        .put("Palette", CompoundBinaryTag.builder().putInt("minecraft:air", 1)
                                .putInt("minecraft:command_block[facing=up]", 0).putInt("minecraft:stone", 200).build())
                        // 200 takes two bytes
                        .putByteArray("Data", new byte[]{0, 0, (byte) 0xC8, 1, 1})
                        .put("BlockEntities", ListBinaryTag.empty()).build())
                .build()).build();
    }

    /** The same from before blocks had names. */
    private static CompoundBinaryTag oldShip() {
        return CompoundBinaryTag.builder().putString("Materials", "Alpha")
                .putShort("Width", (short) 4).putShort("Height", (short) 1).putShort("Length", (short) 1)
                .putByteArray("Blocks", new byte[]{(byte) 137, (byte) 210, 1, 0}).putByteArray("Data", new byte[4]).build();
    }

    private static byte[] file(String root, CompoundBinaryTag content) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            BinaryTagIO.writer().writeNamed(Map.entry(root, content), out, BinaryTagIO.Compression.GZIP);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private CompoundBinaryTag stored() throws IOException {
        return BinaryTagIO.unlimitedReader().read(storeFolder.resolve(list().getFirst().getId()).resolve("upload.schem"), BinaryTagIO.Compression.GZIP);
    }

    @Test
    @DisplayName("a schematic is kept without its command blocks, and still there after a restart")
    void keepsSchematic() throws IOException {
        final byte[] file = file("", ship(1));
        assertEquals(new UploadStatus(1, UploadStatus.DONE, file.length, null), upload("My ship.schem", file));
        MockBukkit.unmock();
        start();

        final Uploads.Upload upload = list().getFirst();
        assertEquals("My ship", upload.getName());
        assertEquals(Uploads.Upload.SCHEMATIC, upload.getKind());
        assertEquals(file.length, upload.getSize());
        final CompoundBinaryTag blocks = stored().getCompound("Schematic").getCompound("Blocks");
        // WorldEdit wants the numbers without gaps
        assertEquals(CompoundBinaryTag.builder().putInt("minecraft:air", 0).putInt("minecraft:stone", 1).build(), blocks.getCompound("Palette"));
        assertArrayEquals(new byte[]{0, 0, 1, 0}, blocks.getByteArray("Data"));
    }

    @Test
    @DisplayName("an old schematic loses them too")
    void keepsOldSchematic() throws IOException {
        assertEquals(UploadStatus.DONE, upload("ship.schematic", file("Schematic", oldShip())).getState());
        assertArrayEquals(new byte[]{0, 0, 1, 0}, stored().getByteArray("Blocks"));
    }

    @Test
    @DisplayName("the first version of the format gets its number of states right")
    void keepsFirstVersion() throws IOException {
        final CompoundBinaryTag blocks = ship(1).getCompound("Schematic").getCompound("Blocks");
        upload("ship.schem", file("Schematic", ship(1).getCompound("Schematic").remove("Blocks").putInt("PaletteMax", 3)
                .put("Palette", blocks.getCompound("Palette")).putByteArray("BlockData", blocks.getByteArray("Data"))));
        assertEquals(2, stored().getInt("PaletteMax"));
        assertArrayEquals(new byte[]{0, 0, 1, 0}, stored().getByteArray("BlockData"));
    }

    @Test
    @DisplayName("a file that has arrived is kept when the server stops")
    void keepsOnStop() {
        final byte[] file = file("", ship(1));
        tell(builder, new StartUpload(1, "ship.schem", file.length));
        server.getMessenger().dispatchIncomingMessage(builder, UploadPart.CHANNEL, UploadPart.encode(1, file));
        server.getPluginManager().disablePlugin(plugin);
        assertEquals(1, store.saves.stream().filter(entry -> Upload.of(entry).isPresent()).count());
    }

    @Test
    @DisplayName("a world is visited as a spectator, and is fetched again for the next visitor")
    void visitsWorld() throws IOException {
        final byte[] region = Worlds.region(0, 2, Worlds.pack(Worlds.chunk(1)));
        assertEquals(UploadStatus.DONE, upload("spawn_final.zip", Worlds.zip(Map.of("level.dat", Worlds.level(1), "region/r.0.0.mca", region))).getState());
        final Uploads.Upload upload = list().getFirst();
        assertEquals(Uploads.Upload.WORLD, upload.getKind());
        final World lobby = builder.getWorld();

        visit(upload);
        final World world = builder.getWorld();
        assertEquals(Upload.WORLDS, world.getKey().getNamespace());
        assertEquals(new Location(world, 8.5, 70, -2.5), builder.getLocation());
        assertEquals(GameMode.SPECTATOR, builder.getGameMode());
        assertEquals(new Visit(upload.getId(), "spawn_final"), sent.getLast());
        Files.writeString(world.getWorldPath().resolve("region/r.0.0.mca"), "changed");

        builder.teleport(lobby.getSpawnLocation());
        server.getScheduler().performTicks(3);
        assertEquals(GameMode.CREATIVE, builder.getGameMode());
        assertEquals(new Visit(null, null), sent.getLast());
        assertNull(server.getWorld(world.getKey()));
        assertFalse(Files.exists(world.getWorldPath()));

        visit(upload);
        assertTrue(Files.size(builder.getWorld().getWorldPath().resolve("region/r.0.0.mca")) > 8192);
    }

    @Test
    @DisplayName("Edit here makes a build of the world, at the same spot, and leaves the upload alone")
    void editsHere() throws IOException {
        final byte[] region = Worlds.region(0, 2, Worlds.pack(Worlds.chunk(1)));
        upload("spawn_final.zip", Worlds.zip(Map.of("level.dat", Worlds.level(1), "region/r.0.0.mca", region)));
        final Uploads.Upload upload = list().getFirst();
        tell(builder, new Press(Press.EDIT_HERE));
        assertInstanceOf(Uploads.class, sent.getLast());

        visit(upload);
        builder.nextComponentMessage();
        tell(builder, new DeleteUpload(upload.getId()));
        assertEquals("spawn_final can't be deleted while someone visits it", plain(builder.nextComponentMessage()));
        tell(builder, new Press(Press.EDIT_HERE));
        assertEquals(new OpenScreen(OpenScreen.NEW_BUILD), sent.getLast());
        tell(builder, new FindBuilds("", 0));
        assertEquals(upload.getId(), ((BuildPage) sent.getLast()).getHere());
        builder.teleport(new Location(builder.getWorld(), 10, 80, -5, 90, 0));
        tell(builder, new CreateBuild("Spawn", upload.getId()));
        server.getScheduler().performTicks(10);

        final World build = builder.getWorld();
        assertEquals("Spawn", BuildNames.of(build).orElseThrow());
        assertEquals(new Location(build, 10, 80, -5, 90, 0), builder.getLocation());
        assertEquals(GameMode.CREATIVE, builder.getGameMode());
        assertTrue(builder.isFlying());
        assertEquals(new Location(build, 8, 70, -3), build.getSpawnLocation());
        assertTrue(Files.size(build.getWorldPath().resolve("region/r.0.0.mca")) > 8192);
        assertTrue(store.saves.contains(BuildNames.entry("Spawn")));
        assertFalse(Files.exists(build.getWorldPath().resolve("spawn.json")));
        assertEquals(List.of(upload), list());
    }

    @Test
    @DisplayName("an upload that a lead builder deletes is gone from the list and the store")
    void deletes() throws IOException {
        final byte[] file = file("", ship(1));
        upload("a.schem", file);
        upload("b.schem", file);
        final Uploads.Upload upload = list().stream().filter(kept -> kept.getName().equals("a")).findAny().orElseThrow();
        store.down = true;
        tell(builder, new DeleteUpload(upload.getId()));
        assertEquals("Could not delete a. Try again in a moment", plain(builder.nextComponentMessage()));
        store.down = false;
        builder.addAttachment(plugin, Builders.LEAD_PERMISSION, false);
        tell(builder, new DeleteUpload(upload.getId()));
        assertEquals(2, list().size());

        builder.addAttachment(plugin, Builders.LEAD_PERMISSION, true);
        tell(builder, new DeleteUpload(upload.getId()));
        assertEquals(List.of("b"), ((Uploads) sent.getLast()).getUploads().stream().map(Uploads.Upload::getName).toList());
        assertFalse(Files.exists(storeFolder.resolve(upload.getId())));
    }

    @Test
    @DisplayName("an upload that is gone can't be visited")
    void visitsNothing() {
        final World lobby = builder.getWorld();
        tell(builder, new LoadUpload(new Upload(Uploads.Upload.WORLD, 1, 2, "gone").entry()));
        assertEquals(lobby, builder.getWorld());
        assertEquals("Opening gone", plain(builder.nextComponentMessage()));
        assertEquals("Could not open gone. Try again in a moment", plain(builder.nextComponentMessage()));
    }

    private void visit(Uploads.Upload upload) {
        tell(builder, new LoadUpload(upload.getId()));
        server.getScheduler().performTicks(3);
    }

    private String plain(Component message) {
        return BuildTranslations.plain(builder, message);
    }

    static Stream<Arguments> refused() {
        final CompoundBinaryTag ship = ship(1).getCompound("Schematic");
        return Stream.of(
                Arguments.of("a file that is no NBT", "Hello".getBytes(StandardCharsets.UTF_8), "Broken or too large"),
                Arguments.of("half a file", Arrays.copyOf(file("", ship(1)), 60), "Broken or too large"),
                Arguments.of("other NBT", file("", CompoundBinaryTag.builder().putString("a", "b").build()), "Not a world or a schematic"),
                Arguments.of("a newer version", file("", ship(Integer.MAX_VALUE)), "From a newer Minecraft version"),
                Arguments.of("less blocks than it says", file("", CompoundBinaryTag.builder()
                        .put("Schematic", ship.putShort("Width", (short) 5)).build()), "Broken or too large"),
                Arguments.of("a block without a state", file("", CompoundBinaryTag.builder().put("Schematic", ship.put("Blocks",
                        ship.getCompound("Blocks").putByteArray("Data", new byte[]{0, 0, 1, (byte) 0xC9, 1}))).build()), "Broken or too large"),
                Arguments.of("a zip bomb", file("", CompoundBinaryTag.builder().putByteArray("a", new byte[200 << 20]).build()), "Broken or too large"),
                Arguments.of("millions of tiny tags", file("", CompoundBinaryTag.builder().put("a", ListBinaryTag.from(
                        Collections.nCopies(3_000_000, CompoundBinaryTag.empty()))).build()), "Broken or too large"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    @DisplayName("is refused with the reason, and nothing is kept:")
    void refused(String what, byte[] file, String reason) throws IOException {
        assertEquals(new UploadStatus(1, UploadStatus.REFUSED, 0, reason), upload("ship.schem", file));
        assertEquals(List.of(), list());
        try (Stream<Path> left = Files.list(plugin.getDataPath().resolve("uploads"))) {
            assertEquals(List.of(), left.toList());
        } catch (NoSuchFileException none) {
            // Never made
        }
    }

    @Test
    @DisplayName("the size is limited")
    void largest() {
        tell(builder, new StartUpload(1, "ship.schem", (500L << 20) + 1));
        assertEquals("Larger than 500 MB", ((UploadStatus) sent.getLast()).getProblem());
    }

    @Test
    @DisplayName("so is the number")
    void most() throws IOException {
        for (int i = 0; i < 100; i++) {
            Files.createDirectories(storeFolder.resolve(new Upload(Uploads.Upload.SCHEMATIC, i, 1, "ship").entry()));
        }
        tell(builder, new StartUpload(1, "ship.schem", 2));
        assertEquals("There are already 100 uploads", ((UploadStatus) sent.getLast()).getProblem());
    }

    @Test
    @DisplayName("more bytes than were announced end it")
    void tooMany() {
        tell(builder, new StartUpload(1, "ship.schem", 2));
        part(builder, 1, new byte[3]);
        assertEquals(UploadStatus.REFUSED, ((UploadStatus) sent.getLast()).getState());
    }

    @Test
    @DisplayName("parts of a file that was replaced are skipped")
    void replaced() {
        tell(builder, new StartUpload(1, "a.schem", 10));
        tell(builder, new StartUpload(2, "b.schem", 10));
        part(builder, 1, new byte[4]);
        part(builder, 2, new byte[3]);
        assertEquals(new UploadStatus(2, UploadStatus.SENDING, 3, null), sent.getLast());
    }

    @Test
    @DisplayName("a visitor can't upload")
    void visitor() {
        final PlayerMock visitor = join("Guest", false);
        tell(visitor, new StartUpload(1, "ship.schem", 2));
        part(visitor, 1, new byte[2]);
        tell(visitor, new FindUploads());
        assertEquals(List.of(), sent);
    }

    @ParameterizedTest
    @CsvSource({"ship.schem, ship", "ship v1.2.schematic, ship v1.2", "../../etc/x.schem, ....etcx", "§cRed.schem, cRed", ".schem, upload",
            "a very long name that nobody wants to read.schem, a very long name that nobody wan"})
    @DisplayName("a file's name becomes a plain one")
    void names(String file, String name) {
        assertEquals(name, Upload.nameOf(file));
        final Upload upload = new Upload(Uploads.Upload.SCHEMATIC, 1, 2, name);
        assertEquals(Optional.of(upload), Upload.of(upload.entry()));
    }
}
