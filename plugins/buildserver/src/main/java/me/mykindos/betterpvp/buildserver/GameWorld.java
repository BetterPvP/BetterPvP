package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import lombok.experimental.UtilityClass;

/** A world the way game servers load it, with a level.dat that holds its rules. A build has none. */
@UtilityClass
class GameWorld {

    private static final Path LEVEL = Path.of("level.dat");
    /** Where Minecraft 26.1 and newer keep the overworld. Older ones have it beside level.dat. */
    private static final Path OVERWORLD = Path.of("dimensions", "minecraft", "overworld");
    /** Beside level.dat and Minecraft's own. Every other file is from a plugin, such as the datapoints. */
    private static final Set<String> RULES = Set.of("level.dat", "level.dat_old", "session.lock", "uid.dat", "paper-world.yml", "icon.png",
            "data", "poi", "DIM-1", "DIM1", "dimensions", "datapacks", "playerdata", "players", "stats", "advancements");
    /** The camp's map, which goes with its blocks. */
    private static final Path MAP = Path.of("data", "bpvp_map.dat");

    /** Moves what someone built into the folder of a build, with the spawn beside it. */
    static void toBuild(Path world, Path build) throws IOException {
        Folders.delete(build);
        Files.createDirectories(build);
        final Path terrain = Files.isDirectory(world.resolve(OVERWORLD).resolve("region")) ? world.resolve(OVERWORLD) : world;
        move(terrain, build);
        // Game servers also take files of plugins from beside level.dat
        move(world, build);
        WorldSpawn.write(BoundedNbt.read(() -> new GZIPInputStream(Files.newInputStream(world.resolve(LEVEL)))).getCompound("Data"), build);
    }

    private static void move(Path from, Path build) throws IOException {
        for (Path file : builtIn(from)) {
            if (Files.notExists(build.resolve(file.getFileName()))) {
                Files.move(file, build.resolve(file.getFileName()));
            }
        }
        if (Files.exists(from.resolve(MAP)) && Files.notExists(build.resolve(MAP))) {
            Files.createDirectories(build.resolve(MAP).getParent());
            Files.move(from.resolve(MAP), build.resolve(MAP));
        }
    }

    private static List<Path> builtIn(Path terrain) throws IOException {
        try (Stream<Path> files = Files.list(terrain)) {
            return files.filter(file -> !RULES.contains(file.getFileName().toString())).toList();
        }
    }
}
