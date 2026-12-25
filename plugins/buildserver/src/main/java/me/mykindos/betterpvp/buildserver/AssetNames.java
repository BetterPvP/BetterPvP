package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;

/** The names of the structures and models that game servers have, in the way that datapoints write them. */
@Singleton
class AssetNames {

    private static final String MODEL_END = ".bbmodel";

    private final BuildServerPlugin plugin;
    private final AssetStore store;
    private final LivePlaces live;
    /** Without a kind until its names are read. */
    private volatile Map<Kind, List<String>> names = Map.of();
    /** The versions the names were last read from. */
    private List<Collection<AssetVersion>> read = List.of();

    @Inject
    AssetNames(BuildServerPlugin plugin, AssetStore store, LivePlaces live) {
        this.plugin = plugin;
        this.store = store;
        this.live = live;
    }

    /**
     * Reads the names beside the main thread, when something was published since they were last read. Every read downloads
     * from the asset store, so this is for when someone enters a build and after a publish, not for every change.
     */
    void refresh() {
        live.read();
        live.getReading().thenRun(this::readChanged);
    }

    private synchronized void readChanged() {
        final List<Collection<AssetVersion>> now = List.of(List.copyOf(live.getStructures()), List.copyOf(live.getModels()));
        if (now.equals(read)) {
            return;
        }
        read = now;
        // Game servers keep a structure in the folder that its asset is in
        final CompletableFuture<List<String>> structures = read(now.getFirst(), StructureWorlds.FILE_END, (version, name) ->
                version.getAsset().substring(0, version.getAsset().lastIndexOf('/') + 1) + name);
        final CompletableFuture<List<String>> models = read(now.getLast(), MODEL_END, (version, name) ->
                // What the plugins that draw models call it
                name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_"));
        structures.thenCombine(models, (structure, model) -> Map.of(Kind.STRUCTURE, structure, Kind.MODEL, model)).whenComplete((found, error) -> {
            if (error == null) {
                names = found;
            } else {
                plugin.getSLF4JLogger().error("Could not read the names of structures and models", error);
                synchronized (this) {
                    read = List.of();
                }
            }
        });
    }

    private CompletableFuture<List<String>> read(Collection<AssetVersion> versions, String end, BiFunction<AssetVersion, String, String> naming) {
        return store.files(versions, end).thenApply(files -> versions.stream().flatMap(version -> files.getOrDefault(version.getId(), List.of()).stream()
                .map(file -> naming.apply(version, file.substring(0, file.length() - end.length())))).sorted().toList());
    }

    /** Empty for another kind, and as long as the asset store can't be read. */
    Optional<List<String>> of(Kind kind) {
        return Optional.ofNullable(names.get(kind)).filter(found -> !found.isEmpty());
    }
}
