package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Getter;
import me.mykindos.betterpvp.buildmod.protocol.MissingModel;
import me.mykindos.betterpvp.buildmod.protocol.PublishBuild;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.Region;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/** Publishes builds to the asset store, for lead builders. Game servers load what is live when they start. */
@Singleton
class Publisher {

    private final BuildServerPlugin plugin;
    private final Builds builds;
    private final BuildStore store;
    private final AssetStore assets;
    private final LivePlaces live;
    private final PublishChecks checks;
    private final ModelSources models;
    private final Executor main;
    private boolean busy;
    /** Ended with the server, it would leave the asset store locked. */
    @Getter
    private CompletableFuture<Void> sending = CompletableFuture.completedFuture(null);

    @Inject
    Publisher(BuildServerPlugin plugin, Builds builds, BuildStore store, AssetStore assets, LivePlaces live, PublishChecks checks, ModelSources models) {
        this.plugin = plugin;
        this.builds = builds;
        this.store = store;
        this.assets = assets;
        this.live = live;
        this.checks = checks;
        this.models = models;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
    }

    boolean canPublish(Player player) {
        return Builders.isLead(player) && assets.isWritable();
    }

    /** Tells the player's mod what the build they are in can go live as. */
    void offer(Player player) {
        final Optional<String> build = BuildNames.of(player.getWorld());
        if (build.isEmpty()) {
            tell(player, NamedTextColor.RED, "no-build");
            return;
        }
        final World world = player.getWorld();
        final Set<String> placed = placedIn(datapointsIn(world).orElse(List.of()));
        // The models are read from its files
        world.save(true);
        live.read().thenApplyAsync(read -> modelsIn(world.getWorldPath())).thenCompose(models::missing).exceptionally(error -> {
            // Publishing checks it again
            plugin.getSLF4JLogger().error("Could not look at the models in {}", build.get(), error);
            return List.of();
        }).thenAcceptAsync(missing -> ModMessages.send(plugin, player, new PublishOptions(build.get(), live.getPlaces().stream()
                .map(place -> new PublishOptions.Place(place.getName(), live.buildOf(place).orElse(null), place.getDatapoints().stream()
                        .map(name -> new PublishOptions.Datapoint(name, placed.contains(name))).toList())).toList(), missing)), main);
    }

    private static Set<String> modelsIn(Path build) {
        try {
            return UsedModels.in(build);
        } catch (IOException e) {
            throw new CompletionException(e);
        }
    }

    void publish(Player player, PublishBuild request) {
        final World world = player.getWorld();
        final String build = request.getBuild();
        final Optional<Place> place = live.find(request.getPlace());
        if (BuildNames.of(world).filter(name -> name.equals(build)).isEmpty() || request.getPlace() != null && place.isEmpty()) {
            tell(player, NamedTextColor.RED, "no-build");
            return;
        }
        final Optional<List<Region>> datapoints = datapointsIn(world);
        if (datapoints.isEmpty()) {
            tell(player, NamedTextColor.RED, "failed", build);
            return;
        }
        final Set<String> placed = placedIn(datapoints.get());
        final Optional<String> missing = place.stream().flatMap(chosen -> chosen.getDatapoints().stream())
                .filter(name -> !placed.contains(name)).findFirst();
        if (missing.isPresent()) {
            tell(player, NamedTextColor.RED, "missing", build, place.orElseThrow().getName(), missing.get());
            return;
        }
        final Optional<Component> problem = checks.find(build, datapoints.get());
        if (problem.isPresent()) {
            player.sendMessage(problem.get());
            return;
        }
        run(player, build, work -> send(build, place.orElse(null), world.getSpawnLocation(), player.getName(), work)
                .thenApply(lacking -> lacking.map(model -> missing(build, model))
                        .orElseGet(() -> place.isPresent() ? message("live", build, place.get().getName()) : message("done", build))));
    }

    static Component missing(String build, MissingModel model) {
        return message("model-" + model.getReason(), build, model.getName()).color(NamedTextColor.RED);
    }

    /**
     * Publishes something, unless something else still is, and tells the player how it went. Done when it is over, also when it
     * failed.
     *
     * @param work gets an empty folder for its files, and answers what to tell the player
     */
    CompletableFuture<Void> run(Player player, String build, Function<Path, CompletableFuture<Component>> work) {
        if (busy) {
            tell(player, NamedTextColor.RED, "busy");
            return CompletableFuture.completedFuture(null);
        }
        busy = true;
        tell(player, NamedTextColor.GREEN, "started", build);
        final Path folder = plugin.getDataPath().resolve("publish");
        // A server that was killed leaves its files
        delete(folder);
        return work.apply(folder).whenComplete((done, error) -> delete(folder)).handleAsync((message, error) -> {
            busy = false;
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not publish {}", build, error);
                tell(player, NamedTextColor.RED, "failed", build);
            } else {
                player.sendMessage(message.colorIfAbsent(NamedTextColor.GREEN));
            }
            return null;
        }, main);
    }

    CompletableFuture<Void> toStore(String asset, String type, Path folder, String author, String build) {
        sending = assets.publish(asset, type, folder, author, build);
        return sending;
    }

    /** Answers the model that keeps it from going live, if one does. */
    private CompletableFuture<Optional<MissingModel>> send(String build, @Nullable Place place, Location spawn, String author, Path work) {
        final Path files = work.resolve("build");
        // Read again first, since what goes live replaces the newest version
        return live.refresh()
                .thenComposeAsync(read -> keepLive(place), main)
                .thenComposeAsync(kept -> builds.saved(build), main)
                .thenCompose(saved -> store.load(BuildNames.entry(build), files))
                .thenApply(loaded -> modelsIn(files))
                .thenCompose(used -> models.missing(used).thenCompose(missing -> missing.isEmpty()
                        ? goLive(build, place, spawn, author, files, work.resolve("world"), used).thenApply(done -> Optional.empty())
                        : CompletableFuture.completedFuture(Optional.of(missing.getFirst()))));
    }

    private CompletableFuture<Void> goLive(String build, @Nullable Place place, Location spawn, String author, Path files, Path world, Set<String> used) {
        final String name = place == null ? "builds/" + BuildNames.plain(build) : place.getWorld();
        return rules(live.liveIn(name), world)
                .thenCompose(rules -> {
                    try {
                        BuildDatapoints.finish(files);
                        GameWorld.replace(world, files, spawn);
                        models.write(used, world.resolve(ModelSources.FILE));
                    } catch (IOException e) {
                        throw new CompletionException(e);
                    }
                    return toStore(name, AssetVersion.WORLD, world, author, build);
                })
                // It is published, also when the list can't be read again
                .thenComposeAsync(done -> live.refresh().exceptionally(error -> null), main);
    }

    /** What is live as the place becomes a build if it didn't come from one, so that it can go live again. */
    private CompletableFuture<Void> keepLive(@Nullable Place place) {
        final Optional<AssetVersion> version = Optional.ofNullable(place).flatMap(chosen -> live.liveIn(chosen.getWorld()));
        return version.isPresent() && version.get().getBuild() == null ? builds.keepLive(place.getName()) : CompletableFuture.completedFuture(null);
    }

    /** Fills a folder with the version whose rules stay. */
    private CompletableFuture<Void> rules(Optional<AssetVersion> version, Path world) {
        if (version.isPresent()) {
            return assets.load(version.get(), world);
        }
        try {
            GameWorld.createRules(world);
            return CompletableFuture.completedFuture(null);
        } catch (IOException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    /** Empty when the file is broken. */
    private Optional<List<Region>> datapointsIn(World world) {
        try {
            return Optional.of(BuildDatapoints.allDatapoints(world));
        } catch (UncheckedIOException e) {
            plugin.getSLF4JLogger().error("Could not read the datapoints of {}", world.getKey(), e);
            return Optional.empty();
        }
    }

    /** The names of those that have a direction. Places take no other kind. */
    private static Set<String> placedIn(List<Region> datapoints) {
        return datapoints.stream().filter(PerspectiveRegion.class::isInstance)
                .map(datapoint -> datapoint.getName().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    private void delete(Path folder) {
        try {
            Folders.delete(folder);
        } catch (IOException e) {
            plugin.getSLF4JLogger().warn("Could not delete {}", folder, e);
        }
    }

    private static void tell(Player player, NamedTextColor color, String key, String... words) {
        player.sendMessage(message(key, words).color(color));
    }

    private static Component message(String key, String... words) {
        return Component.translatable("buildserver.publish." + key, List.of(words).stream().map(Component::text).toList());
    }
}
