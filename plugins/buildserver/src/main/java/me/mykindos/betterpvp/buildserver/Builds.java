package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

/**
 * The builds, each a world of its own. A build is fetched from the store when someone opens it, and everyone who opens
 * it is in the same world. Called on the main thread, and the futures complete there.
 */
@Singleton
class Builds {

    /** Holds the world's id. Two loaded worlds can't have the same one. */
    private static final Path IDENTITY = Path.of("data", "paper", "metadata.dat");

    private final BuildServerPlugin plugin;
    private final Lobby lobby;
    private final BuildStore store;
    private final LivePlaces live;
    private final StructureWorlds structures;
    private final Executor main;
    private final Map<String, CompletableFuture<Optional<OpenBuild>>> open = new HashMap<>();
    private volatile Set<String> names = Set.of();
    private CompletableFuture<Set<String>> listing;

    @Inject
    Builds(BuildServerPlugin plugin, Lobby lobby, BuildStore store, LivePlaces live, StructureWorlds structures) {
        this.plugin = plugin;
        this.lobby = lobby;
        this.store = store;
        this.live = live;
        this.structures = structures;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
        this.listing = readNames();
    }

    /** The names once the store has been read. Reads it again when that failed. */
    CompletableFuture<Collection<String>> list() {
        if (listing.isCompletedExceptionally()) {
            listing = readNames();
        }
        return listing.thenCombineAsync(live.read(), (read, done) -> getNames(), main);
    }

    /** The builds' names as last read, for tab completion. */
    Collection<String> getNames() {
        return Stream.of(names, open.keySet(), live.getBuilds(), structures.getNames()).flatMap(Set::stream).distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    /** Empty when there is no such build. */
    CompletableFuture<Optional<World>> open(String name) {
        final Optional<StructureSet> set = structures.find(name);
        if (open.containsKey(name)) {
            return world(set.isPresent() ? addNew(name, set.get()) : open.get(name));
        }
        final CompletableFuture<Optional<World>> saved = loaded(name, store.load(BuildNames.entry(name), copyOf(name)));
        return world(track(name, set.isPresent() ? saved.thenComposeAsync(world -> openStructures(set.get(), world), main) : saved
                .thenComposeAsync(world -> world.isPresent() ? CompletableFuture.completedFuture(world.map(found -> opened(name, found))) : openLive(name), main)));
    }

    /** The world of a set stays loaded. Whoever enters it while it is empty finds what was published since. */
    private CompletableFuture<Optional<OpenBuild>> addNew(String name, StructureSet set) {
        final CompletableFuture<Optional<OpenBuild>> opened = open.get(name);
        if (!opened.isDone() || opened.isCompletedExceptionally() || !opened.join().orElseThrow().getWorld().getPlayers().isEmpty()) {
            return opened;
        }
        return track(name, structures.addMissing(opened.join().orElseThrow().getWorld(), set).handle((done, error) -> {
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not add new structures to {}", name, error);
            }
            return opened.join();
        }));
    }

    /** There is always a build for a set of structures, also before the store has it. */
    private CompletableFuture<Optional<OpenBuild>> openStructures(StructureSet set, Optional<World> saved) {
        final World world = saved.orElseGet(() -> {
            delete(folderOf(set.getName()));
            return structures.create(BuildNames.world(set.getName()));
        });
        return structures.addMissing(world, set)
                .thenApplyAsync(done -> Optional.of(saved.isPresent() ? opened(set.getName(), world) : openedNew(set.getName(), world)), main);
    }

    /** Makes a build of a live world that didn't come from one. */
    private CompletableFuture<Optional<OpenBuild>> openLive(String name) {
        return loaded(name, live.fetch(name, copyOf(name)))
                .thenApplyAsync(world -> world.map(found -> openedNew(name, arrange(name, found))), main);
    }

    /**
     * Makes a build of a live world that didn't come from one, even when there is a build with its name, which may have
     * changed since. It gets a number after its name then.
     */
    CompletableFuture<Void> keepLive(String place) {
        return fetchNames().thenComposeAsync(names -> {
            final String name = Stream.iterate(1, number -> number + 1).map(number -> number == 1 ? place : place + " " + number)
                    .filter(free -> !isTaken(free, names) && !isTaken(free, open.keySet())).findFirst().orElseThrow();
            return track(name, loaded(name, live.fetch(place, copyOf(name)))
                    .thenApplyAsync(world -> world.map(found -> openedNew(name, arrange(name, found))), main)).thenComposeAsync(kept -> saved(name), main);
        }, main);
    }

    /** A build that starts as a copy of another one, or empty without one. Answers nothing when the name is taken. */
    CompletableFuture<Optional<World>> create(String name, @Nullable String from) {
        // Before the new build is among them, so that none can wait for itself
        return isTaken(name, open.keySet()) ? CompletableFuture.completedFuture(Optional.empty())
                : create(name, saved(from), () -> from == null ? emptyWorld(name) : copiedWorld(name, BuildNames.entry(from)));
    }

    /** A build that starts as an uploaded world. Answers nothing when the name is taken. */
    CompletableFuture<Optional<World>> createFrom(String name, Upload from) {
        return create(name, CompletableFuture.completedFuture(null), () -> copiedWorld(name, from.entry()).thenApplyAsync(world -> arrange(name, world), main));
    }

    /** Readies a world from outside. */
    private World arrange(String name, World world) {
        VoidWorld.calm(world);
        final Location spawn = WorldSpawn.take(folderOf(name));
        spawn.setWorld(world);
        world.setSpawnLocation(spawn);
        return world;
    }

    private CompletableFuture<Optional<World>> create(String name, CompletableFuture<Void> source, Supplier<CompletableFuture<World>> maker) {
        if (isTaken(name, open.keySet())) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return world(track(name, fetchNames().thenCombine(live.read(), (names, read) -> names).thenComposeAsync(names -> {
            if (isTaken(name, names) || isTaken(name, live.getBuilds()) || isTaken(name, structures.getNames())) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            return source.thenCompose(done -> maker.get()).thenApplyAsync(world -> Optional.of(openedNew(name, world)), main);
        }, main)));
    }

    /** Names that only differ in capitals are too easy to mix up. */
    private static boolean isTaken(String name, Collection<String> names) {
        return names.stream().anyMatch(name::equalsIgnoreCase);
    }

    /** Done once the store has a build as it looks now. */
    CompletableFuture<Void> saved(@Nullable String name) {
        if (name != null && !open.containsKey(name) && !names.contains(name)
                && (live.getBuilds().contains(name) || structures.find(name).isPresent())) {
            return open(name).thenCompose(world -> saved(name));
        }
        return open.containsKey(name)
                ? open.get(name).thenComposeAsync(build -> build.orElseThrow().getFolder().saveFully(), main)
                : CompletableFuture.completedFuture(null);
    }

    private CompletableFuture<World> emptyWorld(String name) {
        return CompletableFuture.supplyAsync(() -> {
            // An earlier try that failed may have left something
            delete(folderOf(name));
            return VoidWorld.create(plugin.getServer(), BuildNames.world(name));
        }, main);
    }

    private CompletableFuture<World> copiedWorld(String name, String entry) {
        return loaded(name, store.load(entry, copyOf(name)).thenApply(found -> {
            if (!found) {
                throw new IllegalArgumentException("The store has no " + entry);
            }
            delete(copyOf(name).resolve(IDENTITY));
            return true;
        })).thenApply(Optional::orElseThrow);
    }

    /** Loads the world of a build once its copy is filled. Empty when there was nothing to fill it with. */
    private CompletableFuture<Optional<World>> loaded(String name, CompletableFuture<Boolean> filled) {
        return filled.thenApply(found -> {
            if (found) {
                copyToWorld(name);
            }
            return found;
        }).thenApplyAsync(found -> found ? Optional.of(load(name)) : Optional.empty(), main);
    }

    private World load(String name) {
        final NamespacedKey key = BuildNames.world(name);
        return structures.find(name).isPresent() ? structures.load(key) : VoidWorld.load(plugin.getServer(), key);
    }

    /** Every build that is loaded. */
    Collection<OpenBuild> getOpen() {
        return open.values().stream()
                .filter(build -> build.isDone() && !build.isCompletedExceptionally())
                .flatMap(build -> build.join().stream())
                .toList();
    }

    /** One that turns out not to exist, or fails, can be tried again. */
    private CompletableFuture<Optional<OpenBuild>> track(String name, CompletableFuture<Optional<OpenBuild>> build) {
        open.put(name, build);
        return build.whenCompleteAsync((opened, error) -> {
            if (error != null || opened.isEmpty()) {
                open.remove(name, build);
            }
        }, main);
    }

    private CompletableFuture<Optional<World>> world(CompletableFuture<Optional<OpenBuild>> build) {
        return build.thenApplyAsync(opened -> opened.map(OpenBuild::getWorld), main);
    }

    private OpenBuild opened(String name, World world) {
        return new OpenBuild(world, BuildNames.entry(name), copyOf(name), store, main, plugin.getSLF4JLogger());
    }

    /** One the store doesn't have yet. */
    private OpenBuild openedNew(String name, World world) {
        final OpenBuild build = opened(name, world);
        build.getFolder().saveAsNew();
        return build;
    }

    private CompletableFuture<Set<String>> readNames() {
        return fetchNames().whenComplete((read, error) -> {
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not read the list of builds", error);
            }
        });
    }

    private CompletableFuture<Set<String>> fetchNames() {
        return store.entries().thenApply(entries -> names = entries.stream()
                .flatMap(entry -> BuildNames.of(entry).stream())
                .collect(Collectors.toUnmodifiableSet()));
    }

    private void copyToWorld(String name) {
        try {
            Folders.mirror(copyOf(name), folderOf(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void delete(Path path) {
        try {
            Folders.delete(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path copyOf(String name) {
        return plugin.getDataPath().resolve("builds").resolve(BuildNames.world(name).getKey());
    }

    private Path folderOf(String name) {
        return lobby.folderOf(BuildNames.world(name));
    }
}
