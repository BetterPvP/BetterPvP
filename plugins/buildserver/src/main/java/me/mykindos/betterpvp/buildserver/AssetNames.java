package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.BinaryOperator;
import lombok.Getter;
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
    /** The group of each model, which is the asset it is published in. */
    @Getter
    private volatile Map<String, String> groups = Map.of();
    /** The asset of each structure. */
    private volatile Map<String, String> structures = Map.of();
    /** The versions the names were last read from. */
    private List<Collection<AssetVersion>> read = List.of();
    private CompletableFuture<Void> reading = CompletableFuture.completedFuture(null);

    @Inject
    AssetNames(BuildServerPlugin plugin, AssetStore store, LivePlaces live) {
        this.plugin = plugin;
        this.store = store;
        this.live = live;
    }

    /**
     * Reads the names beside the main thread, when something was published since they were last read. Every read downloads
     * from the asset store, so this is for when someone enters a build and around a publish, not for every change. Fails
     * when the names can't be read.
     */
    CompletableFuture<Void> refresh() {
        live.read();
        return live.getReading().thenCompose(done -> readChanged());
    }

    private synchronized CompletableFuture<Void> readChanged() {
        final List<Collection<AssetVersion>> now = List.of(List.copyOf(live.getStructures()), List.copyOf(live.getModels()));
        if (now.equals(read)) {
            return reading;
        }
        read = now;
        // Game servers keep a structure in the folder that its asset is in
        final CompletableFuture<Map<String, String>> found = read(now.getFirst(), StructureWorlds.FILE_END, (version, name) ->
                version.getAsset().substring(0, version.getAsset().lastIndexOf('/') + 1) + name);
        final CompletableFuture<Map<String, String>> models = read(now.getLast(), MODEL_END, (version, name) ->
                // What the plugins that draw models call it
                name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_"));
        reading = found.thenAcceptBoth(models, (structure, model) -> {
            names = Map.of(Kind.STRUCTURE, List.copyOf(structure.keySet()), Kind.MODEL, List.copyOf(model.keySet()));
            groups = model;
            structures = structure;
        }).whenComplete((done, error) -> {
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not read the names of structures and models", error);
                synchronized (this) {
                    read = List.of();
                }
            }
        });
        return reading;
    }

    /** The asset of each name, in the order of the names. Of two files with one name it is the first asset, which the resource pack takes too. */
    private CompletableFuture<Map<String, String>> read(Collection<AssetVersion> versions, String end, BiFunction<AssetVersion, String, String> naming) {
        return store.files(versions, end).thenApply(files -> {
            final Map<String, String> assets = new TreeMap<>();
            versions.forEach(version -> files.getOrDefault(version.getId(), List.of()).forEach(file ->
                    assets.merge(naming.apply(version, file.substring(0, file.length() - end.length())), version.getAsset(), BinaryOperator.minBy(Comparator.naturalOrder()))));
            return assets;
        });
    }

    /** The version that game servers load a structure from. */
    Optional<AssetVersion> versionOf(String structure) {
        return Optional.ofNullable(structures.get(structure)).flatMap(live::structure);
    }

    /** Empty for another kind, and as long as the asset store can't be read. */
    Optional<List<String>> of(Kind kind) {
        return Optional.ofNullable(names.get(kind)).filter(found -> !found.isEmpty());
    }
}
