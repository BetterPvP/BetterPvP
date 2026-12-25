package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import lombok.Getter;
import me.mykindos.betterpvp.buildmod.protocol.PublishBuild;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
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
    private final Executor main;
    private boolean busy;
    /** Ended with the server, it would leave the asset store locked. */
    @Getter
    private CompletableFuture<Void> sending = CompletableFuture.completedFuture(null);

    @Inject
    Publisher(BuildServerPlugin plugin, Builds builds, BuildStore store, AssetStore assets, LivePlaces live) {
        this.plugin = plugin;
        this.builds = builds;
        this.store = store;
        this.assets = assets;
        this.live = live;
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
        final Set<String> placed = datapointsIn(player.getWorld());
        live.read().thenRunAsync(() -> ModMessages.send(plugin, player, new PublishOptions(build.get(), live.getPlaces().stream()
                .map(place -> new PublishOptions.Place(place.getName(), live.buildOf(place).orElse(null), place.getDatapoints().stream()
                        .map(name -> new PublishOptions.Datapoint(name, placed.contains(name))).toList())).toList())), main);
    }

    void publish(Player player, PublishBuild request) {
        final World world = player.getWorld();
        final String build = request.getBuild();
        final Optional<Place> place = live.find(request.getPlace());
        if (BuildNames.of(world).filter(name -> name.equals(build)).isEmpty() || request.getPlace() != null && place.isEmpty()) {
            tell(player, NamedTextColor.RED, "no-build");
            return;
        }
        final Set<String> placed = datapointsIn(world);
        final Optional<String> missing = place.stream().flatMap(chosen -> chosen.getDatapoints().stream())
                .filter(name -> !placed.contains(name)).findFirst();
        if (missing.isPresent()) {
            tell(player, NamedTextColor.RED, "missing", build, place.orElseThrow().getName(), missing.get());
            return;
        }
        if (busy) {
            tell(player, NamedTextColor.RED, "busy");
            return;
        }
        busy = true;
        tell(player, NamedTextColor.GREEN, "started", build);
        send(build, place.orElse(null), world.getSpawnLocation(), player.getName()).whenCompleteAsync((done, error) -> {
            busy = false;
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not publish {}", build, error);
                tell(player, NamedTextColor.RED, "failed", build);
            } else if (place.isPresent()) {
                tell(player, NamedTextColor.GREEN, "live", build, place.get().getName());
            } else {
                tell(player, NamedTextColor.GREEN, "done", build);
            }
        }, main);
    }

    private CompletableFuture<Void> send(String build, @Nullable Place place, Location spawn, String author) {
        final Path work = plugin.getDataPath().resolve("publish");
        final Path files = work.resolve("build");
        final Path world = work.resolve("world");
        final String name = place == null ? "builds/" + BuildNames.plain(build) : place.getWorld();
        // Read again first, since what goes live replaces the newest version
        return live.refresh()
                .thenComposeAsync(read -> keepLive(place), main)
                .thenComposeAsync(kept -> builds.saved(build), main)
                .thenCompose(saved -> store.load(BuildNames.entry(build), files))
                .thenCompose(loaded -> rules(live.liveIn(name), world))
                .thenCompose(rules -> {
                    try {
                        GameWorld.replace(world, files, spawn);
                        MapperFiles.finish(world);
                    } catch (IOException e) {
                        throw new CompletionException(e);
                    }
                    sending = assets.publish(name, world, author, build);
                    return sending;
                })
                .whenComplete((done, error) -> delete(work))
                // It is published, also when the list can't be read again
                .thenComposeAsync(done -> live.refresh().exceptionally(error -> null), main);
    }

    /** What is live as the place becomes a build if it didn't come from one, so that it can go live again. */
    private CompletableFuture<Void> keepLive(@Nullable Place place) {
        final Optional<PublishedWorld> version = Optional.ofNullable(place).flatMap(chosen -> live.liveIn(chosen.getWorld()));
        return version.isPresent() && version.get().getBuild() == null ? builds.keepLive(place.getName()) : CompletableFuture.completedFuture(null);
    }

    /** Fills a folder with the version whose rules stay. */
    private CompletableFuture<Void> rules(Optional<PublishedWorld> version, Path world) {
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

    private Set<String> datapointsIn(World world) {
        try {
            return MapperFiles.datapointsIn(world.getWorldPath());
        } catch (IOException | RuntimeException e) {
            plugin.getSLF4JLogger().error("Could not read the datapoints of {}", world.getKey(), e);
            return Set.of();
        }
    }

    private void delete(Path folder) {
        try {
            Folders.delete(folder);
        } catch (IOException e) {
            plugin.getSLF4JLogger().warn("Could not delete {}", folder, e);
        }
    }

    private static void tell(Player player, NamedTextColor color, String key, String... words) {
        player.sendMessage(Component.translatable("buildserver.publish." + key, color, List.of(words).stream().map(Component::text).toList()));
    }
}
