package me.mykindos.betterpvp.buildserver;

import com.google.gson.Gson;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import org.bukkit.Location;

/**
 * An uploaded world, in a zip. Of everything in it only the overworld's blocks and entities and the spawn are used. No
 * file is unpacked under the name it has in the zip, and a link in it is read as the text it is.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
class WorldFile {

    /** Unpacked. */
    private static final long MOST_BYTES = 1024L * 1024 * 1024;
    /** Every zip with something in it starts with these. */
    private static final byte[] ZIP = {'P', 'K', 3, 4};
    private static final String LEVEL = "level.dat";
    private static final Pattern OUTSIDE = Pattern.compile("/.*|[A-Za-z]:.*|(.*/)?\\.\\.(/.*)?");
    private static final Pattern REGION = Pattern.compile("(?:region|entities)/r\\.(-?\\d{1,6})\\.(-?\\d{1,6})\\.mca");
    /** Where Minecraft 26.1 and newer keep the overworld. Older ones have it beside level.dat. */
    private static final String OVERWORLD = "dimensions/minecraft/overworld/";
    /** Beside the world's own files. */
    static final String SPAWN = "spawn.json";
    private static final Gson GSON = new Gson();

    private final ZipFile zip;
    /** By their path from the folder that holds level.dat. */
    private final Map<String, ZipEntry> files;
    private final Path folder;
    private final int newestVersion;
    private long left = MOST_BYTES;

    static boolean isZip(Path upload) throws IOException {
        try (InputStream in = Files.newInputStream(upload)) {
            return Arrays.equals(in.readNBytes(ZIP.length), ZIP);
        }
    }

    /** Checks the whole world and writes a clean copy of what is used into the folder. */
    static void read(Path upload, Path folder, int newestVersion) throws IOException {
        // Older programs write names in any encoding, and this one takes every byte
        try (ZipFile zip = new ZipFile(upload.toFile(), StandardCharsets.ISO_8859_1)) {
            final List<? extends ZipEntry> entries = zip.stream().filter(entry -> !entry.isDirectory()).toList();
            if (entries.stream().anyMatch(entry -> OUTSIDE.matcher(nameOf(entry)).matches())) {
                throw new UploadRefusedException("broken");
            }
            final String level = entries.stream().map(WorldFile::nameOf)
                    .filter(name -> name.equals(LEVEL) || name.endsWith("/" + LEVEL))
                    .min(Comparator.comparingInt(String::length)).orElseThrow(() -> new UploadRefusedException("unknown"));
            final String root = level.substring(0, level.length() - LEVEL.length());
            new WorldFile(zip, entries.stream().filter(entry -> nameOf(entry).startsWith(root))
                    .collect(Collectors.toMap(entry -> nameOf(entry).substring(root.length()), entry -> entry, (first, second) -> second)),
                    folder, newestVersion).read();
        } catch (ZipException | EOFException e) {
            throw new UploadRefusedException("broken");
        }
    }

    /** Some programs write Windows paths. */
    private static String nameOf(ZipEntry entry) {
        return entry.getName().replace('\\', '/');
    }

    private void read() throws IOException {
        final String overworld = files.keySet().stream().anyMatch(name -> name.startsWith(OVERWORLD + "region/")) ? OVERWORLD : "";
        final List<String> regions = files.keySet().stream()
                .filter(name -> name.startsWith(overworld) && REGION.matcher(name.substring(overworld.length())).matches()).toList();
        // A Bedrock world has a level.dat too
        if (regions.stream().noneMatch(name -> name.startsWith(overworld + "region/"))) {
            throw new UploadRefusedException("unknown");
        }
        final CompoundBinaryTag level = BoundedNbt.read(() -> new GZIPInputStream(zip.getInputStream(files.get(LEVEL)))).getCompound("Data");
        if (level.getInt("DataVersion") > newestVersion) {
            throw new UploadRefusedException("newer");
        }
        Files.writeString(folder.resolve(SPAWN), GSON.toJson(Spawn.of(level)));
        for (String name : regions) {
            read(name, folder.resolve(name.substring(overworld.length())));
        }
    }

    private void read(String name, Path target) throws IOException {
        final Matcher position = REGION.matcher(target.getParent().getFileName() + "/" + target.getFileName());
        position.matches();
        final Path unpacked = Files.createTempFile("region", null);
        try {
            unpack(files.get(name), unpacked);
            // Minecraft makes empty ones
            if (Files.size(unpacked) > 0) {
                Files.createDirectories(target.getParent());
                final String chunks = name.substring(0, name.lastIndexOf('/') + 1);
                new RegionFile(Integer.parseInt(position.group(1)), Integer.parseInt(position.group(2)), newestVersion,
                        (chunk, mostBytes) -> readLargeChunk(chunks + chunk, mostBytes)).clean(unpacked, target);
            }
        } finally {
            Files.delete(unpacked);
        }
    }

    private byte[] readLargeChunk(String name, int mostBytes) throws IOException {
        final ZipEntry entry = files.get(name);
        if (entry == null) {
            throw new UploadRefusedException("broken");
        }
        try (InputStream in = zip.getInputStream(entry)) {
            final byte[] chunk = in.readNBytes(mostBytes);
            count(chunk.length);
            return chunk;
        }
    }

    private void count(int bytes) throws UploadRefusedException {
        left -= bytes;
        if (left < 0) {
            throw new UploadRefusedException("broken");
        }
    }

    /** The size a zip gives for a file can be a lie, so the bytes are counted. */
    private void unpack(ZipEntry entry, Path target) throws IOException {
        try (InputStream in = zip.getInputStream(entry); OutputStream out = Files.newOutputStream(target)) {
            final byte[] buffer = new byte[1 << 16];
            for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
                count(read);
                out.write(buffer, 0, read);
            }
        }
    }

    /** Where people arrive in a world that {@link #read} wrote. */
    static Location spawnOf(Path folder) {
        try {
            final Spawn spawn = GSON.fromJson(Files.readString(folder.resolve(SPAWN)), Spawn.class);
            return new Location(null, spawn.x + 0.5, spawn.y, spawn.z + 0.5);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Value
    private static class Spawn {
        int x;
        int y;
        int z;

        static Spawn of(CompoundBinaryTag level) {
            final int[] position = level.getCompound("spawn").getIntArray("pos");
            return position.length == 3
                    ? new Spawn(position[0], position[1], position[2])
                    // Before Minecraft 1.21.9
                    : new Spawn(level.getInt("SpawnX"), level.getInt("SpawnY"), level.getInt("SpawnZ"));
        }
    }
}
