package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.Executor;
import lombok.Getter;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.World;
import org.slf4j.Logger;

/** A build that is loaded. */
class OpenBuild {

    /** Files with a running clock in them, which the server rewrites in a world nobody touches too. */
    private static final Set<Path> CLOCKS = Set.of(
            Path.of("data", "minecraft", "raids.dat"),
            Path.of("data", "paper", "level_overrides.dat"));

    @Getter
    private final World world;
    @Getter
    private final SavedFolder folder;
    private final Path copy;
    /** These two are in a file with a clock, so they are compared here. */
    private Location spawn;
    private Difficulty difficulty;

    OpenBuild(World world, String entry, Path copy, BuildStore store, Executor main, Logger logger) {
        this.world = world;
        this.copy = copy;
        this.spawn = world.getSpawnLocation();
        this.difficulty = world.getDifficulty();
        this.folder = new SavedFolder(entry, copy, this::copyWorld, store, main, logger);
    }

    /**
     * Writes the world out and copies it. It is saved from the copy, since the server keeps writing to the world's own
     * folder. Answers whether the build changed.
     */
    private boolean copyWorld() throws IOException {
        world.save(true);
        final boolean files = !CLOCKS.containsAll(Folders.mirror(world.getWorldPath(), copy));
        final boolean settings = !world.getSpawnLocation().equals(spawn) || world.getDifficulty() != difficulty;
        spawn = world.getSpawnLocation();
        difficulty = world.getDifficulty();
        return files || settings;
    }
}
