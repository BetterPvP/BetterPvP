package me.mykindos.betterpvp.buildserver;

import lombok.experimental.UtilityClass;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;

/** Worlds that generate nothing. */
@UtilityClass
class VoidWorld {

    private static final int FLOOR = 64;
    private static final int RADIUS = 4;

    static World load(Server server, NamespacedKey key) {
        return server.createWorld(new WorldCreator(key)
                .type(WorldType.FLAT)
                .generatorSettings("{\"layers\":[],\"biome\":\"minecraft:the_void\"}")
                .generateStructures(false));
    }

    /** A new one, always at noon and without mobs, with a small platform to stand on. */
    static World create(Server server, NamespacedKey key) {
        final World world = load(server, key);
        calm(world);
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                world.getBlockAt(x, FLOOR, z).setType(Material.SMOOTH_STONE);
            }
        }
        world.setSpawnLocation(new Location(world, 0.5, FLOOR + 1, 0.5));
        return world;
    }

    /** Always at noon and without mobs. */
    static void calm(World world) {
        world.setDifficulty(Difficulty.PEACEFUL);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setTime(6000);
    }
}
