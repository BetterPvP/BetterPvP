package me.mykindos.betterpvp.buildserver;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.Value;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.IntArrayBinaryTag;
import org.bukkit.Location;

/** Where people arrive in a world from outside, in a file beside the world's own until the world is loaded. */
@Value
class WorldSpawn {

    private static final Gson GSON = new Gson();
    private static final String FILE = "spawn.json";

    int x;
    int y;
    int z;

    /** Takes it from what a level.dat holds under Data. */
    static void write(CompoundBinaryTag level, Path folder) throws IOException {
        final int[] position = level.getCompound("spawn").getIntArray("pos");
        final WorldSpawn spawn = position.length == 3
                ? new WorldSpawn(position[0], position[1], position[2])
                // Before Minecraft 1.21.9
                : new WorldSpawn(level.getInt("SpawnX"), level.getInt("SpawnY"), level.getInt("SpawnZ"));
        Files.writeString(folder.resolve(FILE), GSON.toJson(spawn));
    }

    /** Puts it into the data of a level.dat, the way that one holds it. */
    static CompoundBinaryTag move(CompoundBinaryTag level, Location spawn) {
        if (level.contains("spawn")) {
            return level.put("spawn", level.getCompound("spawn")
                    .put("pos", IntArrayBinaryTag.intArrayBinaryTag(spawn.getBlockX(), spawn.getBlockY(), spawn.getBlockZ())));
        }
        return level.putInt("SpawnX", spawn.getBlockX()).putInt("SpawnY", spawn.getBlockY()).putInt("SpawnZ", spawn.getBlockZ());
    }

    static Location read(Path folder) {
        try {
            final WorldSpawn spawn = GSON.fromJson(Files.readString(folder.resolve(FILE)), WorldSpawn.class);
            return new Location(null, spawn.x + 0.5, spawn.y, spawn.z + 0.5);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The same, and the file is gone afterwards. */
    static Location take(Path folder) {
        final Location spawn = read(folder);
        try {
            Files.delete(folder.resolve(FILE));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return spawn;
    }
}
