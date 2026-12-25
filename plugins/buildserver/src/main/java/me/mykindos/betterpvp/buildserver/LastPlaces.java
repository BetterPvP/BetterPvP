package me.mykindos.betterpvp.buildserver;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import lombok.Getter;
import lombok.Value;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** Where each player was last, so a builder comes back to it on the next build server too. */
@Singleton
class LastPlaces {

    private static final String ENTRY = "last-places";

    private final Executor main;
    private final Path folder;
    @Getter
    private final SavedFolder saved;
    private final Gson gson = new Gson();
    private final CompletableFuture<Map<UUID, Place>> places;
    private boolean changed;

    @Inject
    LastPlaces(BuildServerPlugin plugin, BuildStore store) {
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
        this.folder = plugin.getDataPath().resolve(ENTRY);
        this.saved = new SavedFolder(ENTRY, folder, this::write, store, main, plugin.getSLF4JLogger());
        this.places = store.load(ENTRY, folder).thenApply(found -> found ? read() : new HashMap<>());
        places.exceptionally(error -> {
            plugin.getSLF4JLogger().error("Could not read where builders were last", error);
            return null;
        });
    }

    /** Null when the player has not been in a build. Fails when the store can't be read. */
    CompletableFuture<Place> of(UUID player) {
        return places.thenApplyAsync(known -> known.get(player), main);
    }

    /** Nothing is remembered until the earlier places are read, since saving would then drop them. */
    void remember(Player player) {
        if (!isRead()) {
            return;
        }
        Builds.nameOf(player.getWorld()).ifPresent(build -> {
            final Location at = player.getLocation();
            final Place place = new Place(build, at.getX(), at.getY(), at.getZ(), at.getYaw(), at.getPitch());
            changed |= !place.equals(places.join().put(player.getUniqueId(), place));
        });
    }

    private boolean write() throws IOException {
        if (!changed) {
            return false;
        }
        Files.createDirectories(folder);
        Files.writeString(file(), gson.toJson(places.join()));
        changed = false;
        return true;
    }

    private boolean isRead() {
        return places.isDone() && !places.isCompletedExceptionally();
    }

    private Map<UUID, Place> read() {
        try {
            return gson.fromJson(Files.readString(file()), new TypeToken<HashMap<UUID, Place>>() { }.getType());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path file() {
        return folder.resolve("places.json");
    }

    @Value
    static class Place {
        String build;
        double x;
        double y;
        double z;
        float yaw;
        float pitch;

        Location in(World world) {
            return new Location(world, x, y, z, yaw, pitch);
        }
    }
}
