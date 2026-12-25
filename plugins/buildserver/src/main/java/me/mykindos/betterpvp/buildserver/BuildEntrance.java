package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/** Takes builders into the build they ask for, or tells them why not. */
@Singleton
class BuildEntrance {

    private final BuildServerPlugin plugin;
    private final Builds builds;
    /** Who waits for a build. Every load waits in line with the saves, so nobody gets more than one. */
    private final Set<UUID> waiting = new HashSet<>();

    @Inject
    BuildEntrance(BuildServerPlugin plugin, Builds builds) {
        this.plugin = plugin;
        this.builds = builds;
    }

    void open(Player player, String name) {
        enter(player, name, builds::open, "buildserver.build.missing", World::getSpawnLocation);
    }

    /** From a build, an uploaded world or nothing. In a copy of the world they are in, the player stays where they are. */
    void create(Player player, String name, @Nullable String from) {
        final Optional<Upload> upload = Optional.ofNullable(from).flatMap(Upload::of).filter(Upload::isWorld);
        final NamespacedKey source = from == null ? null : upload.map(Upload::toWorld).orElseGet(() -> BuildNames.world(from));
        enter(player, name, wanted -> upload.isPresent() ? builds.createFrom(wanted, upload.get()) : builds.create(wanted, from),
                "buildserver.build.taken", world -> {
            if (!player.getWorld().getKey().equals(source)) {
                return world.getSpawnLocation();
            }
            final Location place = player.getLocation();
            place.setWorld(world);
            return place;
        });
    }

    private void enter(Player player, String name, Function<String, CompletableFuture<Optional<World>>> action, String refusal,
                       Function<World, Location> arrival) {
        if (!BuildNames.isName(name)) {
            tell(player, NamedTextColor.RED, "buildserver.build.bad-name", name);
            return;
        }
        if (!waiting.add(player.getUniqueId())) {
            return;
        }
        tell(player, NamedTextColor.GREEN, "buildserver.build.opening", name);
        action.apply(name).whenComplete((world, error) -> {
            waiting.remove(player.getUniqueId());
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not open the build {}", name, error);
                tell(player, NamedTextColor.RED, "buildserver.build.failed", name);
            } else if (world.isEmpty()) {
                tell(player, NamedTextColor.RED, refusal, name);
            } else {
                player.teleportAsync(arrival.apply(world.get()));
            }
        });
    }

    private static void tell(Player player, NamedTextColor color, String key, String name) {
        player.sendMessage(Component.translatable(key, color, Component.text(name)));
    }
}
