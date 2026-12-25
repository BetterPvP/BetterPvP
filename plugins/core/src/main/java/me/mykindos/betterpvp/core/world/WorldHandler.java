package me.mykindos.betterpvp.core.world;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import lombok.SneakyThrows;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Bukkit;
import org.bukkit.Location;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Singleton
@CustomLog
public class WorldHandler {

    private final Core core;

    @Getter
    private final HashMap<String, Location> spawnLocations;

    @Inject
    WorldHandler(Core core) {
        this.core = core;
        this.spawnLocations = new HashMap<>();
    }

    public Set<BPvPWorld> getWorlds() {
        final Set<BPvPWorld> worlds = new HashSet<>();
        worlds.addAll(Bukkit.getWorlds().stream().map(BPvPWorld::new).toList());
        worlds.addAll(UtilWorld.getUnloadedWorlds().stream().map(BPvPWorld::new).toList());

        return worlds.stream()
                .sorted(Comparator.comparing(BPvPWorld::isLoaded).reversed()
                        .thenComparing(BPvPWorld::getName))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public Location getSpawnLocation() {
        // return random location from spawnLocations, assuming it has values
        if (!spawnLocations.isEmpty()) {
            return spawnLocations.values().stream().toList().get(UtilMath.randomInt(spawnLocations.size()));
        } else {
            // return default spawn location
            return UtilWorld.getDefaultWorld().getSpawnLocation();
        }
    }

    /** Reads the configured spawns. One in a world this server doesn't have is left out. */
    public void loadSpawnLocations() {
        spawnLocations.clear();

        var configSection = core.getConfig().getConfigurationSection("spawns");
        if(configSection == null) return;

        configSection.getKeys(false).forEach(key -> {
            Location spawnPoint = UtilWorld.stringToLocation(configSection.getString(key));
            if (spawnPoint.getWorld() == null) {
                return;
            }
            spawnLocations.put(key, spawnPoint);
            log.info("Loaded spawn point {} at {}", key, spawnPoint).submit();
        });
    }

    @SneakyThrows
    public void deleteWorld(BPvPWorld world) {
        world.unloadWorld();
        UtilWorld.deleteWorldFolders(world.getName());
    }
}
