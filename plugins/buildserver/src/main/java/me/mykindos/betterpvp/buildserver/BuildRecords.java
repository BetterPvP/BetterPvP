package me.mykindos.betterpvp.buildserver;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import me.mykindos.betterpvp.buildmod.protocol.BuildPicture;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/** What the list of builds shows beside their names: a picture of each and which were opened last. {@link LastPlaces} saves it. */
@Singleton
class BuildRecords {

    private final Gson gson = new Gson();
    private final Map<String, Entry> entries = new HashMap<>();
    /** The builds whose picture isn't in the folder yet. */
    private final Set<String> newPictures = new HashSet<>();
    private boolean changed;
    private long last;

    @Inject
    BuildRecords() {
    }

    /** Call this when a builder comes into a world or leaves it. */
    void visited(World world) {
        BuildNames.of(world).ifPresent(build -> {
            entryOf(build).opened = now();
            changed = true;
        });
    }

    /** Keeps a picture of the build that a player is in, in place of the one before. They can have left what it shows. */
    void keep(Player player, BuildPicture picture) {
        if (!player.getWorld().getKey().toString().equals(picture.getBuild())) {
            return;
        }
        BuildNames.of(player.getWorld()).ifPresent(build -> picture.bytes().ifPresent(jpeg -> {
            final Entry entry = entryOf(build);
            entry.jpeg = jpeg;
            entry.pictured = now();
            newPictures.add(build);
            changed = true;
        }));
    }

    /** Never the same twice, so that there is always an order. */
    private long now() {
        last = Math.max(last + 1, System.currentTimeMillis());
        return last;
    }

    private Entry entryOf(String build) {
        return entries.computeIfAbsent(build, name -> new Entry());
    }

    long openedAt(String build) {
        return entries.containsKey(build) ? entries.get(build).opened : 0;
    }

    /** 0 without a picture. */
    long picturedAt(String build) {
        return entries.containsKey(build) ? entries.get(build).pictured : 0;
    }

    /** Null without one. */
    @Nullable BuildPicture pictureOf(String build) {
        return picturedAt(build) == 0 ? null : BuildPicture.of(build, picturedAt(build), entries.get(build).jpeg);
    }

    /** Takes in what an earlier build server saved. What happened on this one since is newer. */
    void add(Map<String, Entry> saved) {
        saved.forEach((build, before) -> entries.merge(build, before, (now, earlier) -> {
            if (now.pictured == 0) {
                now.pictured = earlier.pictured;
                now.jpeg = earlier.jpeg;
            }
            return now;
        }));
    }

    /** Off the main thread. */
    Map<String, Entry> read(Path folder) throws IOException {
        if (!Files.exists(list(folder))) {
            return Map.of();
        }
        final Map<String, Entry> saved = gson.fromJson(Files.readString(list(folder)), new TypeToken<HashMap<String, Entry>>() { }.getType());
        for (Map.Entry<String, Entry> build : saved.entrySet()) {
            if (build.getValue().pictured != 0) {
                build.getValue().jpeg = Files.readAllBytes(picture(folder, build.getKey()));
            }
        }
        return saved;
    }

    /** Answers whether there was something new to write. */
    boolean write(Path folder) throws IOException {
        if (!changed) {
            return false;
        }
        Files.createDirectories(folder);
        for (String build : newPictures) {
            Files.write(picture(folder, build), entries.get(build).jpeg);
        }
        Files.writeString(list(folder), gson.toJson(entries));
        newPictures.clear();
        changed = false;
        return true;
    }

    private static Path list(Path folder) {
        return folder.resolve("builds.json");
    }

    private static Path picture(Path folder, String build) {
        return folder.resolve(BuildNames.encode(build) + ".jpg");
    }

    static class Entry {
        private long opened;
        private long pictured;
        /** In a file of its own. */
        private transient byte[] jpeg;
    }
}
