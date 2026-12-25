package me.mykindos.betterpvp.buildserver;

import dev.brauw.mapper.region.Region;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import me.mykindos.betterpvp.structure.SchematicFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * Publishes the structures of a set that are new or changed. The stages of a building are one asset, so a new version of it
 * keeps the files of the stages that stayed the same.
 */
@Singleton
class StructurePublisher {

    private final BuildServerPlugin plugin;
    private final Builds builds;
    private final StructureWorlds structures;
    private final PlotReader reader;
    private final Publisher publisher;
    private final AssetStore store;
    private final LivePlaces live;
    private final AssetNames names;
    private final ModelSources models;
    private final SchematicFormat format;
    private final Executor main;

    @Inject
    StructurePublisher(BuildServerPlugin plugin, Builds builds, StructureWorlds structures, PlotReader reader, Publisher publisher,
                       AssetStore store, LivePlaces live, AssetNames names, ModelSources models, SchematicFormat format) {
        this.plugin = plugin;
        this.builds = builds;
        this.structures = structures;
        this.reader = reader;
        this.publisher = publisher;
        this.store = store;
        this.live = live;
        this.names = names;
        this.models = models;
        this.format = format;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
    }

    /** Done when it is over, also when it failed. */
    CompletableFuture<Void> publish(Player player) {
        final World world = player.getWorld();
        return structures.find(world).map(set -> publisher.run(player, set.getName(), work -> send(world, set, work, player.getName())))
                .orElseGet(() -> CompletableFuture.completedFuture(null));
    }

    private CompletableFuture<Component> send(World world, StructureSet set, Path work, String author) {
        // Read again first, since the new versions start as the newest ones
        return live.refresh().thenComposeAsync(read -> builds.saved(set.getName()), main).thenComposeAsync(saved -> collectChanged(world, work), main).thenComposeAsync(changed -> {
            CompletableFuture<Void> sent = CompletableFuture.completedFuture(null);
            for (Map.Entry<String, List<Plot>> asset : changed.entrySet()) {
                sent = sent.thenCompose(earlier -> sendAsset(asset.getKey(), work, set, author))
                        .thenRunAsync(() -> structures.published(world, asset.getValue()), main);
            }
            final int count = changed.values().stream().mapToInt(List::size).sum();
            if (count > 0) {
                // They are published, also when their names can't be read again
                sent = sent.thenComposeAsync(done -> live.refresh().thenRun(names::refresh).exceptionally(error -> null), main);
            }
            return sent.thenComposeAsync(done -> builds.saved(set.getName()), main).thenApply(done -> count == 0 ? Component.translatable("buildserver.publish.no-changes")
                    : Component.translatable("buildserver.publish.structures", Component.text(count)));
        }, main);
    }

    /** Writes the files of the changed structures. Answers their plots by asset, as they are once these are published. */
    private CompletableFuture<Map<String, List<Plot>>> collectChanged(World world, Path work) {
        final Map<String, List<Plot>> changed = new TreeMap<>();
        final List<Region> datapoints = MapperFiles.allDatapoints(world);
        CompletableFuture<Void> collected = CompletableFuture.completedFuture(null);
        for (Plot plot : Plots.read(world).getPlots()) {
            collected = collected.thenComposeAsync(earlier -> reader.read(world, plot, datapoints), main).thenCompose(content -> {
                if (!content.isAnchored() || content.getHash().equals(plot.getPublished())) {
                    return CompletableFuture.completedFuture(null);
                }
                return models.missing(UsedModels.in(content.getSchematic())).thenAccept(missing -> {
                    if (missing.isEmpty()) {
                        final String file = write(content, filesOf(plot.getAsset(), work), plot.fileName());
                        changed.computeIfAbsent(plot.getAsset(), asset -> new ArrayList<>()).add(plot.withPublished(content.getHash()).withFile(file));
                    }
                });
            });
        }
        return collected.thenApply(done -> changed);
    }

    /** Answers the hash of the file. */
    private String write(PlotContent content, Path folder, String name) {
        final Path file = folder.resolve(name);
        try {
            Files.createDirectories(folder);
            try (OutputStream out = Files.newOutputStream(file)) {
                format.write(out, content.getSchematic());
            }
            models.write(UsedModels.in(content.getSchematic()), folder.resolve(name.replace(StructureWorlds.FILE_END, "." + ModelSources.FILE)));
            return Folders.hash(file);
        } catch (IOException e) {
            throw new CompletionException(e);
        }
    }

    private CompletableFuture<Void> sendAsset(String asset, Path work, StructureSet set, String author) {
        final Path version = work.resolve("version").resolve(BuildNames.encode(asset));
        return live.structure(asset).map(newest -> store.load(newest, version)).orElseGet(() -> CompletableFuture.completedFuture(null)).thenCompose(loaded -> {
            try {
                for (Path file : Folders.files(filesOf(asset, work))) {
                    Files.createDirectories(version);
                    Files.move(file, version.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                throw new CompletionException(e);
            }
            return publisher.toStore(asset, AssetVersion.STRUCTURE, version, author, set.getName());
        });
    }

    private static Path filesOf(String asset, Path work) {
        return work.resolve("changed").resolve(BuildNames.encode(asset));
    }
}
