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
import org.bukkit.World;
import org.bukkit.entity.Player;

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
        enter(player, name, builds::open, "buildserver.build.missing");
    }

    void create(Player player, String name) {
        enter(player, name, builds::create, "buildserver.build.taken");
    }

    private void enter(Player player, String name, Function<String, CompletableFuture<Optional<World>>> action, String refusal) {
        if (!Builds.isName(name)) {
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
                player.teleportAsync(world.get().getSpawnLocation());
            }
        });
    }

    private static void tell(Player player, NamedTextColor color, String key, String name) {
        player.sendMessage(Component.translatable(key, color, Component.text(name)));
    }
}
