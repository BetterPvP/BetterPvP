package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.nio.file.Path;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;

/** An empty world with a small platform, where people arrive who have no build to go back to. */
@Singleton
class Lobby {

    static final String WORLD = "lobby";

    private final World world;

    @Inject
    Lobby(BuildServerPlugin plugin) {
        world = VoidWorld.create(plugin.getServer(), NamespacedKey.minecraft(WORLD));
    }

    Location getSpawn() {
        return world.getSpawnLocation();
    }

    /** Where the server keeps any world: dimensions/<namespace>/<name>. */
    Path folderOf(NamespacedKey key) {
        return world.getWorldPath().getParent().resolveSibling(key.getNamespace()).resolve(key.getKey());
    }
}
