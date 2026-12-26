package me.mykindos.betterpvp.buildserver;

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
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import me.mykindos.betterpvp.datapoints.Region;
import me.mykindos.betterpvp.structure.SchematicFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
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
    private final PublishChecks checks;
    private final SchematicFormat format;
    private final Executor main;

    @Inject
    StructurePublisher(BuildServerPlugin plugin, Builds builds, StructureWorlds structures, PlotReader reader, Publisher publisher,
                       AssetStore store, LivePlaces live, AssetNames names, ModelSources models, PublishChecks checks, SchematicFormat format) {
        this.plugin = plugin;
        this.builds = builds;
        this.structures = structures;
        this.reader = reader;
        this.publisher = publisher;
        this.store = store;
        this.live = live;
        this.names = names;
        this.models = models;
        this.checks = checks;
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
        final List<Component> messages = new ArrayList<>();
        // Read again first, since the new versions start as the newest ones
        return live.refresh().thenComposeAsync(read -> builds.saved(set.getName()), main).thenComposeAsync(saved -> collectChanged(world, work, messages), main).thenComposeAsync(changed -> {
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
            return sent.thenComposeAsync(done -> builds.saved(set.getName()), main).thenApply(done -> {
                if (count > 0) {
                    messages.add(Component.translatable("buildserver.publish.structures", Component.text(count)));
                } else if (messages.isEmpty()) {
                    messages.add(Component.translatable("buildserver.publish.no-changes"));
                }
                return Component.join(JoinConfiguration.newlines(), messages);
            });
        }, main);
    }

    /**
     * Writes the files of the changed structures. Answers their plots by asset, as they are once these are published.
     *
     * @param messages gets what is wrong with the datapoints of a structure, which is left out unless the game can do with it
     */
    private CompletableFuture<Map<String, List<Plot>>> collectChanged(World world, Path work, List<Component> messages) {
        final Map<String, List<Plot>> changed = new TreeMap<>();
        final List<Region> datapoints = BuildDatapoints.allDatapoints(world);
        CompletableFuture<Void> collected = CompletableFuture.completedFuture(null);
        for (Plot plot : Plots.read(world).getPlots()) {
            collected = collected.thenComposeAsync(earlier -> reader.read(world, plot, datapoints), main).thenCompose(content -> {
                if (!content.isAnchored() || content.getHash().equals(plot.getPublished())) {
                    return CompletableFuture.completedFuture(null);
                }
                final String structure = StructureSet.titleOf(plot.getStructure());
                final List<Region> placed = PlotReader.inside(world, plot, datapoints);
                final Optional<Component> problem = checks.findInStructure(structure, placed);
                if (problem.isPresent()) {
                    messages.add(problem.get());
                    return CompletableFuture.completedFuture(null);
                }
                return models.missing(UsedModels.in(content.getSchematic())).thenAccept(missing -> {
                    if (missing.isEmpty()) {
                        messages.addAll(checks.findLacking(structure, placed));
                        final String file = write(content, filesOf(plot.getAsset(), work), plot.fileName());
                        changed.computeIfAbsent(plot.getAsset(), asset -> new ArrayList<>()).add(plot.withPublished(content.getHash()).withFile(file));
                    } else {
                        messages.add(Publisher.missing(structure, missing.getFirst()));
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
