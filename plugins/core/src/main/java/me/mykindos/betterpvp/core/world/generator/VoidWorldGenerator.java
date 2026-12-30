package me.mykindos.betterpvp.core.world.generator;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;
import org.jetbrains.annotations.NotNull;

import java.util.Random;

/** Generates a world with nothing in it. */
public class VoidWorldGenerator extends ChunkGenerator {

    /** Without one, Minecraft generates chunk after chunk in search of ground to spawn on. */
    @Override
    public @NotNull Location getFixedSpawnLocation(@NotNull World world, @NotNull Random random) {
        return new Location(world, 0.5, 1, 0.5);
    }
}
