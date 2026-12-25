package me.mykindos.betterpvp.buildserver;

import com.google.gson.Gson;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.jetbrains.annotations.Nullable;

/**
 * What is live as each place. A place whose world didn't come from a build counts as a build with the name of the place,
 * and becomes one when someone opens it.
 */
@Singleton
class LivePlaces {

    private static final Duration FRESH = Duration.ofMinutes(1);
    private static final Duration LONGEST_WAIT = Duration.ofSeconds(10);

    private final BuildServerPlugin plugin;
    private final AssetStore store;
    private final List<Place> places;
    /** By the name of the build. A build can be live as several places. */
    private volatile Map<String, PublishedWorld> live = Map.of();
    /** When the asset store was last read. Null until then. */
    private volatile @Nullable Instant known;
    private CompletableFuture<Void> reading;

    @Inject
    LivePlaces(BuildServerPlugin plugin, AssetStore store) {
        this.plugin = plugin;
        this.store = store;
        this.places = readPlaces();
        this.reading = readLive();
    }

    private static List<Place> readPlaces() {
        try (Reader file = new InputStreamReader(LivePlaces.class.getResourceAsStream("/places.json"), StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(file, Place[].class));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Done once it is known what is live. That is read again when it is older than a minute, without a wait for it. Builds
     * work without the asset store, so this doesn't fail and never takes long.
     */
    CompletableFuture<Void> read() {
        final Instant last = known;
        if (reading.isDone() && (last == null || last.plus(FRESH).isBefore(Instant.now()))) {
            reading = readLive();
        }
        return last != null ? CompletableFuture.completedFuture(null)
                : reading.exceptionally(error -> null).completeOnTimeout(null, LONGEST_WAIT.toSeconds(), TimeUnit.SECONDS);
    }

    private CompletableFuture<Void> readLive() {
        return store.newest().thenAccept(newest -> {
            live = byBuild(newest);
            known = Instant.now();
        }).whenComplete((done, error) -> {
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not read what is live", error);
            }
        });
    }

    private Map<String, PublishedWorld> byBuild(Collection<PublishedWorld> newest) {
        final Map<String, String> names = places.stream().collect(Collectors.toMap(Place::getWorld, Place::getName));
        final Map<String, PublishedWorld> builds = new HashMap<>();
        for (PublishedWorld version : newest) {
            if (names.containsKey(version.getWorld())) {
                builds.put(version.getBuild() == null ? names.get(version.getWorld()) : version.getBuild(), version);
            }
        }
        return Map.copyOf(builds);
    }

    /** The builds that are live. */
    Set<String> getBuilds() {
        return live.keySet();
    }

    /** Fills the folder of a build with the world that is live under its name. Answers whether there is one. */
    CompletableFuture<Boolean> fetch(String build, Path folder) {
        return read().thenCompose(done -> fetchLive(build, folder));
    }

    private CompletableFuture<Boolean> fetchLive(String build, Path folder) {
        final PublishedWorld version = live.get(build);
        if (version == null) {
            return CompletableFuture.completedFuture(false);
        }
        final Path world = plugin.getDataPath().resolve("live").resolve(BuildNames.encode(build));
        return store.load(version, world).thenApply(done -> {
            try {
                GameWorld.toBuild(world, folder);
                Folders.delete(world);
                return true;
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        });
    }
}
