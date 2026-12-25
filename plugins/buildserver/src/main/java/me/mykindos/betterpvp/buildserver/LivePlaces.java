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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

/**
 * What is live as each place. A place whose world didn't come from a build counts as a build with the name of the place,
 * and becomes one when someone opens it.
 */
@Singleton
class LivePlaces {

    private static final Duration FRESH = Duration.ofMinutes(1);
    static final Duration LONGEST_WAIT = Duration.ofSeconds(10);

    private final BuildServerPlugin plugin;
    private final AssetStore store;
    private final List<Place> places;
    /** The newest version of each world. */
    private volatile Map<String, AssetVersion> live = Map.of();
    /** The newest version of each structure. */
    @Getter
    private volatile Collection<AssetVersion> structures = List.of();
    /** The newest version of each group of models. */
    @Getter
    private volatile Collection<AssetVersion> models = List.of();
    private volatile Set<String> published = Set.of();
    /** When the asset store was last read. Null until then. */
    private volatile @Nullable Instant known;
    /** The last look at the asset store, which may still go on. */
    @Getter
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

    /** Reads again what is live. Done once it is known. */
    CompletableFuture<Void> refresh() {
        reading = readLive();
        return reading;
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
        return store.versions().thenAccept(versions -> {
            live = newest(versions, AssetVersion.WORLD);
            structures = newest(versions, AssetVersion.STRUCTURE).values();
            models = newest(versions, AssetVersion.MODEL).values();
            published = versions.stream().map(AssetVersion::getBuild).filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
            known = Instant.now();
        }).whenComplete((done, error) -> {
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not read what is live", error);
            }
        });
    }

    private static Map<String, AssetVersion> newest(Collection<AssetVersion> versions, String type) {
        return versions.stream().filter(version -> version.getType().equals(type)).collect(Collectors.toUnmodifiableMap(
                AssetVersion::getAsset, version -> version, (one, other) -> one.getTime().isAfter(other.getTime()) ? one : other));
    }

    List<Place> getPlaces() {
        return places;
    }

    Optional<Place> find(@Nullable String name) {
        return places.stream().filter(place -> place.getName().equals(name)).findAny();
    }

    /** The version of a world that game servers load. */
    Optional<AssetVersion> liveIn(String world) {
        return Optional.ofNullable(live.get(world));
    }

    /** The version of a structure that game servers load. */
    Optional<AssetVersion> structure(String asset) {
        return structures.stream().filter(version -> version.getAsset().equals(asset)).findAny();
    }

    /** The build that is live as a place. */
    Optional<String> buildOf(Place place) {
        return liveIn(place.getWorld()).map(version -> version.getBuild() == null ? place.getName() : version.getBuild());
    }

    /** The builds that are live. */
    Set<String> getBuilds() {
        return places.stream().flatMap(place -> buildOf(place).stream()).collect(Collectors.toUnmodifiableSet());
    }

    /** Whether a build was ever published. */
    boolean isPublished(String build) {
        return published.contains(build) || getBuilds().contains(build);
    }

    /** Fills the folder of a build with the world that is live under its name. Answers whether there is one. */
    CompletableFuture<Boolean> fetch(String build, Path folder) {
        return read().thenCompose(done -> fetchLive(build, folder));
    }

    private CompletableFuture<Boolean> fetchLive(String build, Path folder) {
        final Optional<AssetVersion> version = places.stream().filter(place -> buildOf(place).filter(build::equals).isPresent())
                .findFirst().flatMap(place -> liveIn(place.getWorld()));
        if (version.isEmpty()) {
            return CompletableFuture.completedFuture(false);
        }
        final Path world = plugin.getDataPath().resolve("live").resolve(BuildNames.encode(build));
        return store.load(version.get(), world).thenApply(done -> {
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
