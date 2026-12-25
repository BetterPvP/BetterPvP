package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;

/** An empty world with a small platform, where people arrive. */
@Singleton
class Lobby {

    static final String WORLD = "lobby";
    private static final int FLOOR = 64;
    private static final int RADIUS = 4;

    private final World world;

    @Inject
    Lobby(BuildServerPlugin plugin) {
        world = plugin.getServer().createWorld(new WorldCreator(WORLD)
                .type(WorldType.FLAT)
                .generatorSettings("{\"layers\":[],\"biome\":\"minecraft:the_void\"}")
                .generateStructures(false));
        world.setDifficulty(Difficulty.PEACEFUL);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setTime(6000);
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                world.getBlockAt(x, FLOOR, z).setType(Material.SMOOTH_STONE);
            }
        }
    }

    Location getSpawn() {
        return new Location(world, 0.5, FLOOR + 1, 0.5);
    }
}
