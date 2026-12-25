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
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.bukkit.NamespacedKey;
import org.bukkit.World;

/**
 * The builds, each a world of its own. A build is fetched from the store when someone opens it, and everyone who opens
 * it is in the same world. Called on the main thread, and the futures complete there.
 */
@Singleton
class Builds {

    private static final String NAMESPACE = "build";
    private static final String ENTRY = "build=";
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    private final BuildServerPlugin plugin;
    private final Lobby lobby;
    private final BuildStore store;
    private final Executor main;
    private final Map<String, CompletableFuture<Optional<OpenBuild>>> open = new HashMap<>();
    private volatile Set<String> names = Set.of();
    private CompletableFuture<Set<String>> listing;

    @Inject
    Builds(BuildServerPlugin plugin, Lobby lobby, BuildStore store) {
        this.plugin = plugin;
        this.lobby = lobby;
        this.store = store;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
        this.listing = readNames();
    }

    static boolean isName(String name) {
        return NAME.matcher(name).matches();
    }

    /** The name of the build a world belongs to. */
    static Optional<String> nameOf(World world) {
        return Optional.of(world.getKey()).filter(key -> key.getNamespace().equals(NAMESPACE)).map(NamespacedKey::getKey);
    }

    /** The names once the store has been read. Reads it again when that failed. */
    CompletableFuture<Collection<String>> list() {
        if (listing.isCompletedExceptionally()) {
            listing = readNames();
        }
        return listing.thenApplyAsync(read -> getNames(), main);
    }

    /** The builds' names as last read, for tab completion. */
    Collection<String> getNames() {
        return Stream.concat(names.stream(), open.keySet().stream()).distinct().sorted().toList();
    }

    /** Empty when there is no such build. */
    CompletableFuture<Optional<World>> open(String name) {
        return world(open.containsKey(name) ? open.get(name) : track(name, store.load(ENTRY + name, copyOf(name))
                .thenApply(found -> {
                    if (found) {
                        copyToWorld(name);
                    }
                    return found;
                })
                .thenApplyAsync(found -> found ? Optional.of(opened(name, VoidWorld.load(plugin.getServer(), key(name)))) : Optional.empty(), main)));
    }

    /** Empty when the name is taken. */
    CompletableFuture<Optional<World>> create(String name) {
        if (open.containsKey(name)) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return world(track(name, fetchNames().thenApplyAsync(taken -> {
            if (taken.contains(name)) {
                return Optional.empty();
            }
            final OpenBuild build = opened(name, VoidWorld.create(plugin.getServer(), key(name)));
            build.getFolder().save();
            return Optional.of(build);
        }, main)));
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
        return new OpenBuild(world, ENTRY + name, copyOf(name), store, main, plugin.getSLF4JLogger());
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
                .filter(entry -> entry.startsWith(ENTRY))
                .map(entry -> entry.substring(ENTRY.length()))
                .collect(Collectors.toUnmodifiableSet()));
    }

    private void copyToWorld(String name) {
        try {
            Folders.mirror(copyOf(name), folderOf(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path copyOf(String name) {
        return plugin.getDataPath().resolve("builds").resolve(name);
    }

    /** Where the server keeps the world: dimensions/<namespace>/<name>, beside the lobby's namespace. */
    private Path folderOf(String name) {
        return lobby.getFolder().getParent().resolveSibling(NAMESPACE).resolve(name);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey(NAMESPACE, name);
    }
}
