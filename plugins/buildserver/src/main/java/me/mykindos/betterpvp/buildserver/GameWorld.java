package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;
import org.bukkit.Location;

/** A world the way game servers load it, with a level.dat that holds its rules. A build has none. */
@UtilityClass
class GameWorld {

    private static final Path LEVEL = Path.of("level.dat");
    /** Where Minecraft 26.1 and newer keep the overworld. Older ones have it beside level.dat. */
    private static final Path OVERWORLD = Path.of("dimensions", "minecraft", "overworld");
    /** Beside level.dat and Minecraft's own. And what this server writes beside them. Every other file is from a plugin, such as the datapoints. */
    private static final Set<String> RULES = Set.of("level.dat", "level.dat_old", "session.lock", "uid.dat", "paper-world.yml", "icon.png",
            "data", "poi", "DIM-1", "DIM1", "dimensions", "datapacks", "playerdata", "players", "stats", "advancements", ModelSources.FILE);
    private static final Set<String> TERRAIN = Set.of("region", "entities");
    /** The camp's map, which goes with its blocks. */
    private static final Path MAP = Path.of("data", "bpvp_map.dat");
    /** Has the spawn too, in worlds of Minecraft 26.1 and newer. */
    private static final Path OVERRIDES = Path.of("data", "paper", "level_overrides.dat");

    /** Moves what someone built into the folder of a build, with the spawn beside it. */
    static void toBuild(Path world, Path build) throws IOException {
        Folders.delete(build);
        Files.createDirectories(build);
        final Path terrain = terrainOf(world);
        move(terrain, build);
        // Game servers also take files of plugins from beside level.dat
        move(world, build);
        WorldSpawn.write(read(world.resolve(LEVEL)).getCompound("Data"), build);
    }

    /** Puts a build in place of what was built in a world. The world keeps its rules, and only its spawn moves. */
    static void replace(Path world, Path build, Location spawn) throws IOException {
        final Path terrain = terrainOf(world);
        clear(terrain);
        clear(world);
        if (!terrain.equals(world)) {
            copyPluginFiles(build, world);
        }
        move(build, terrain);
        moveSpawn(world.resolve(LEVEL), "Data", spawn);
        if (Files.exists(terrain.resolve(OVERRIDES))) {
            moveSpawn(terrain.resolve(OVERRIDES), "data", spawn);
        }
    }

    /**
     * A world a server starts on has its plugins' files in the overworld. In one it imports, such as a template, Paper
     * drops those, and only the ones beside level.dat stay.
     */
    private static void copyPluginFiles(Path build, Path world) throws IOException {
        for (Path file : Folders.files(build)) {
            final Path name = build.relativize(file);
            if (name.equals(MAP) || !TERRAIN.contains(name.getName(0).toString()) && !RULES.contains(name.getName(0).toString())) {
                Files.createDirectories(world.resolve(name).getParent());
                Files.copy(file, world.resolve(name));
            }
        }
    }

    private static void clear(Path terrain) throws IOException {
        for (Path file : builtIn(terrain)) {
            Folders.delete(file);
        }
        // Where villagers and beds were
        Folders.delete(terrain.resolve("poi"));
        Files.deleteIfExists(terrain.resolve(MAP));
    }

    private static void moveSpawn(Path file, String data, Location spawn) throws IOException {
        final CompoundBinaryTag read = read(file);
        write(read.put(data, WorldSpawn.move(read.getCompound(data), spawn)), file);
    }

    /**
     * Writes the rules of a world that was never published: always noon, no mobs, and nothing where nobody built. In the
     * form of Minecraft 1.21.8, which Paper converts whether the world is a template or the one a server starts on.
     */
    static void createRules(Path world) throws IOException {
        Files.createDirectories(world);
        final CompoundBinaryTag generator = CompoundBinaryTag.builder().putString("type", "minecraft:flat")
                .put("settings", CompoundBinaryTag.builder().putString("biome", "minecraft:the_void").put("layers", ListBinaryTag.empty()).build()).build();
        write(CompoundBinaryTag.builder().put("Data", CompoundBinaryTag.builder()
                .putInt("DataVersion", 4440).putInt("version", 19133).putInt("GameType", 0).putInt("Difficulty", 2)
                .putString("LevelName", "world").putLong("Time", 0).putLong("DayTime", 6000).putBoolean("initialized", true)
                .put("GameRules", CompoundBinaryTag.builder().putString("doDaylightCycle", "false").putString("doMobSpawning", "false").build())
                .put("Version", CompoundBinaryTag.builder().putInt("Id", 4440).putString("Name", "1.21.8").putBoolean("Snapshot", false).putString("Series", "main").build())
                .put("WorldGenSettings", CompoundBinaryTag.builder().putLong("seed", 0).putBoolean("generate_features", false).putBoolean("bonus_chest", false)
                        .put("dimensions", CompoundBinaryTag.builder().put("minecraft:overworld", CompoundBinaryTag.builder()
                                .putString("type", "minecraft:overworld").put("generator", generator).build()).build()).build())
                .build()).build(), world.resolve(LEVEL));
    }

    private static CompoundBinaryTag read(Path file) throws IOException {
        return BoundedNbt.read(() -> new GZIPInputStream(Files.newInputStream(file)));
    }

    private static void write(CompoundBinaryTag tag, Path file) throws IOException {
        try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(file))) {
            BinaryTagIO.writer().write(tag, out);
        }
    }

    private static Path terrainOf(Path world) {
        return Files.isDirectory(world.resolve(OVERWORLD).resolve("region")) ? world.resolve(OVERWORLD) : world;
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
