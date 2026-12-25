package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.InflaterInputStream;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Location;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("Reading an uploaded world")
class WorldFileTest {

    private static final int VERSION = 5000;
    private static final int ZLIB = 2;

    @TempDir
    private Path disk;

    private Path read(Map<String, byte[]> files) throws IOException {
        return read(Worlds.zip(files));
    }

    private Path read(byte[] zip) throws IOException {
        final Path folder = Files.createDirectories(disk.resolve("out"));
        WorldFile.read(Files.write(disk.resolve("in.zip"), zip), folder, VERSION);
        return folder;
    }

    private static Set<String> files(Path folder) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(Files::isRegularFile).map(file -> folder.relativize(file).toString()).collect(Collectors.toSet());
        }
    }

    private static CompoundBinaryTag chunk(Path region, int index) throws IOException {
        final ByteBuffer bytes = ByteBuffer.wrap(Files.readAllBytes(region));
        assertEquals(1234, bytes.getInt(Worlds.SECTOR + index * 4));
        bytes.position((bytes.getInt(index * 4) >>> 8) * Worlds.SECTOR);
        final int length = bytes.getInt() - 1;
        if (bytes.get() == ZLIB) {
            final byte[] packed = new byte[length];
            bytes.get(packed);
            return unpack(packed);
        }
        return unpack(Files.readAllBytes(region.resolveSibling("c.-27.64.mcc")));
    }

    private static CompoundBinaryTag unpack(byte[] packed) throws IOException {
        return BinaryTagIO.unlimitedReader().read(new InflaterInputStream(new ByteArrayInputStream(packed)));
    }

    private static Map<String, byte[]> world(byte[] region) {
        return new LinkedHashMap<>(Map.of("level.dat", Worlds.level(VERSION), "region/r.0.0.mca", region));
    }

    private static byte[] region(CompoundBinaryTag chunk) {
        return Worlds.region(0, ZLIB, Worlds.pack(chunk));
    }

    @Test
    @DisplayName("keeps the overworld's blocks and entities, and nothing else")
    void keepsWhatIsKnown() throws IOException {
        final byte[] region = Worlds.region(5, ZLIB, Worlds.pack(Worlds.chunk(VERSION)));
        final Map<String, byte[]> files = new LinkedHashMap<>();
        for (String name : List.of("region/r.-1.2.mca", "entities/r.-1.2.mca", "poi/r.-1.2.mca", "DIM-1/region/r.0.0.mca",
                "datapacks/evil/pack.mcmeta", "playerdata/a.dat", "region/readme.txt", "session.lock")) {
            files.put("my world\\" + name.replace('/', '\\'), region);
        }
        files.put("my world/level.dat", Worlds.level(VERSION));
        files.put("my world/region/r.3.3.mca", new byte[0]);
        final Path folder = read(files);

        assertEquals(Set.of("spawn.json", "region/r.-1.2.mca", "entities/r.-1.2.mca"), files(folder));
        final CompoundBinaryTag chunk = chunk(folder.resolve("region/r.-1.2.mca"), 5);
        assertEquals(List.of("minecraft:stone", "minecraft:air"), chunk.getList("sections").getCompound(0).getCompound("block_states")
                .getList("palette").stream().map(state -> ((CompoundBinaryTag) state).getString("Name")).toList());
        assertEquals(List.of("minecraft:chest"), chunk.getList("block_entities").stream()
                .map(entity -> ((CompoundBinaryTag) entity).getString("id")).toList());
        final Location spawn = WorldFile.spawnIn(null, folder);
        assertEquals(List.of(8.5, 70.0, -2.5), List.of(spawn.getX(), spawn.getY(), spawn.getZ()));
    }

    @Test
    @DisplayName("reads a zip whose names are in another encoding")
    void readsOldNames() throws IOException {
        final Map<String, byte[]> files = new LinkedHashMap<>();
        world(region(Worlds.chunk(VERSION))).forEach((name, bytes) -> files.put("Château/" + name, bytes));
        assertEquals(Set.of("spawn.json", "region/r.0.0.mca"), files(read(files)));
    }

    @Test
    @DisplayName("finds the overworld where newer versions keep it")
    void readsNewLayout() throws IOException {
        final Map<String, byte[]> files = world(new byte[1]);
        files.put("dimensions/minecraft/overworld/region/r.0.0.mca", region(Worlds.chunk(VERSION)));
        assertEquals(Set.of("spawn.json", "region/r.0.0.mca"), files(read(files)));
    }

    @Test
    @DisplayName("takes command blocks out of worlds from before blocks had names")
    void cleansNumbers() throws IOException {
        final byte[] blocks = {1, (byte) 137, (byte) 210, (byte) 211, 2};
        final Path folder = read(world(region(CompoundBinaryTag.builder().put("Level", CompoundBinaryTag.builder().put("Sections",
                ListBinaryTag.from(List.of(CompoundBinaryTag.builder().putByteArray("Blocks", blocks).build()))).build()).build())));
        final byte[] cleaned = {1, 0, 0, 0, 2};
        assertTrue(Arrays.equals(cleaned, unpackFirst(folder).getCompound("Level").getList("Sections").getCompound(0).getByteArray("Blocks")));
    }

    private static CompoundBinaryTag unpackFirst(Path folder) throws IOException {
        return chunk(folder.resolve("region/r.0.0.mca"), 0);
    }

    @Test
    @DisplayName("keeps a chunk that is too large for the region in a file of its own")
    void keepsLargeChunks() throws IOException {
        final byte[] noise = new byte[2 << 20];
        new Random(1).nextBytes(noise);
        final CompoundBinaryTag chunk = Worlds.chunk(VERSION).putByteArray("noise", noise);
        final Map<String, byte[]> files = new LinkedHashMap<>(Map.of("level.dat", Worlds.level(VERSION),
                "region/r.-1.2.mca", Worlds.region(5, ZLIB | 128, new byte[0]), "region/c.-27.64.mcc", Worlds.pack(chunk)));
        final Path folder = read(files);
        assertEquals(Set.of("spawn.json", "region/r.-1.2.mca", "region/c.-27.64.mcc"), files(folder));
        assertTrue(Arrays.equals(noise, chunk(folder.resolve("region/r.-1.2.mca"), 5).getByteArray("noise")));
    }

    static Stream<Arguments> refused() {
        final byte[] region = region(Worlds.chunk(VERSION));
        final byte[] twice = region.clone();
        System.arraycopy(region, 0, twice, 4, 4);
        final Map<String, byte[]> outside = world(region);
        outside.put("../../plugins/evil.jar", new byte[1]);
        final Map<String, byte[]> bedrock = Map.of("level.dat", new byte[20], "db/000005.ldb", new byte[20]);
        return Stream.of(
                Arguments.of("a zip without a world", Worlds.zip(Map.of("a.txt", new byte[1])), "unknown"),
                Arguments.of("a Bedrock world", Worlds.zip(bedrock), "unknown"),
                Arguments.of("a file outside the zip's folder", Worlds.zip(outside), "broken"),
                Arguments.of("a link, which a zip keeps as its target", Worlds.zip(world("/etc/passwd".getBytes(StandardCharsets.UTF_8))), "broken"),
                Arguments.of("half a zip", Arrays.copyOf(Worlds.zip(world(region)), 200), "broken"),
                Arguments.of("half a region", Worlds.zip(world(Arrays.copyOf(region, 8200))), "broken"),
                Arguments.of("a broken chunk", Worlds.zip(world(Worlds.region(0, ZLIB, new byte[50]))), "broken"),
                Arguments.of("the same chunk many times", Worlds.zip(world(twice)), "broken"),
                Arguments.of("a missing large chunk", Worlds.zip(world(Worlds.region(0, ZLIB | 128, new byte[0]))), "broken"),
                Arguments.of("a newer world", Worlds.zip(Map.of("level.dat", Worlds.level(VERSION + 1), "region/r.0.0.mca", region)), "newer"),
                Arguments.of("a newer chunk", Worlds.zip(world(region(Worlds.chunk(VERSION + 1)))), "newer"),
                Arguments.of("a chunk with millions of tags", Worlds.zip(world(region(CompoundBinaryTag.builder().put("a", ListBinaryTag.from(
                        Collections.nCopies(3_000_000, CompoundBinaryTag.empty()))).build()))), "broken"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    @DisplayName("refuses")
    void refused(String what, byte[] zip, String reason) {
        final Component refusal = assertThrows(UploadRefusedException.class, () -> read(zip)).getReason();
        assertEquals("buildserver.upload.refused." + reason, ((TranslatableComponent) refusal).key());
    }

    @Test
    @DisplayName("refuses a zip that unpacks to more than a gigabyte")
    void refusesBomb() throws IOException {
        final byte[] zeros = new byte[300 << 20];
        final Map<String, byte[]> files = world(region(Worlds.chunk(VERSION)));
        for (String name : List.of("region/r.1.0.mca", "region/r.2.0.mca", "region/r.3.0.mca", "region/r.4.0.mca")) {
            files.put(name, zeros);
        }
        final byte[] zip = Worlds.zip(files);
        assertThrows(UploadRefusedException.class, () -> read(zip));
    }
}
