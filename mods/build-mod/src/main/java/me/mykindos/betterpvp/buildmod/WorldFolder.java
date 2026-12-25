package me.mykindos.betterpvp.buildmod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Packs the folder of a world, with only the files the server uses. */
final class WorldFolder {

    private static final String LEVEL = "level.dat";
    /** Minecraft 26.1 and newer keep the overworld in the last two. */
    private static final List<String> FOLDERS = List.of("region", "entities",
            "dimensions/minecraft/overworld/region", "dimensions/minecraft/overworld/entities");

    private WorldFolder() {
    }

    /** Answers a zip for the caller to delete. Fails with a {@link NoSuchFileException} when the folder holds no world. */
    static Path pack(Path world) throws IOException {
        final Path zip = Files.createTempFile("world", ".zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            // The chunks are packed already, and the rest is mostly zeros
            out.setLevel(Deflater.BEST_SPEED);
            add(out, LEVEL, world.resolve(LEVEL));
            for (String folder : FOLDERS) {
                if (Files.isDirectory(world.resolve(folder))) {
                    for (Path file : files(world.resolve(folder))) {
                        add(out, folder + "/" + file.getFileName(), file);
                    }
                }
            }
        } catch (IOException e) {
            Files.delete(zip);
            throw e;
        }
        return zip;
    }

    private static List<Path> files(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(Files::isRegularFile).toList();
        }
    }

    private static void add(ZipOutputStream out, String name, Path file) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        Files.copy(file, out);
        out.closeEntry();
    }
}
