package me.mykindos.betterpvp.buildserver;

import dev.brauw.mapper.region.Region;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import me.mykindos.betterpvp.buildmod.protocol.Structures;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** The mod's list of structures: what state each is in, and a way to its plot. Runs on the main thread. */
@Singleton
class StructureList {

    private final BuildServerPlugin plugin;
    private final StructureWorlds structures;
    private final PlotReader reader;
    private final Publisher publisher;
    private final Executor main;
    /** The state of each structure when it was last looked at. No structure is in two sets. */
    private final Map<String, String> states = new HashMap<>();
    /** Looking at every plot takes a while. Whoever asks meanwhile waits for the same look. */
    private final Map<World, CompletableFuture<Void>> looks = new HashMap<>();

    @Inject
    StructureList(BuildServerPlugin plugin, StructureWorlds structures, PlotReader reader, Publisher publisher) {
        this.plugin = plugin;
        this.structures = structures;
        this.reader = reader;
        this.publisher = publisher;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
    }

    /** Sends the list with the states as last known, and again once they are up to date. */
    void send(Player player) {
        final World world = player.getWorld();
        structures.find(world).ifPresent(set -> {
            sendNow(player, world, set);
            looks.computeIfAbsent(world, this::look).thenRunAsync(() -> {
                if (player.isOnline() && player.getWorld().equals(world)) {
                    sendNow(player, world, set);
                }
            }, main);
        });
    }

    /** Sends the list with the states as last known, if the player is in the world of a set. */
    void show(Player player) {
        structures.find(player.getWorld()).ifPresent(set -> sendNow(player, player.getWorld(), set));
    }

    /** Shows everyone in a world a plot that is new or has another size. */
    void showChanged(World world, String structure) {
        states.remove(structure);
        world.getPlayers().stream().filter(Builders::isBuilder).forEach(this::show);
    }

    /** Takes a player to the front of a plot. */
    void enter(Player player, String structure) {
        final World world = player.getWorld();
        if (structures.find(world).isPresent()) {
            Plots.read(world).find(structure).ifPresent(plot -> player.teleportAsync(new Location(world,
                    (plot.getMinX() + plot.getMaxX() + 1) / 2.0, StructureWorlds.GROUND, plot.getMinZ() - Plots.GAP / 2.0, 0, 0)));
        }
    }

    private void sendNow(Player player, World world, StructureSet set) {
        ModMessages.send(plugin, player, new Structures(set.getName(), set.getGroups().stream().map(StructureSet.Group::getName).toList(), Plots.read(world).inRows().stream()
                .map(plot -> new Structures.Structure(plot.getStructure(), StructureSet.titleOf(plot.getStructure()), set.rowOf(plot.getStructure()),
                        states.get(plot.getStructure()), plot.getMinX(), plot.getMinY(), plot.getMinZ(), plot.getMaxX(), plot.getMaxY(), plot.getMaxZ()))
                .toList(), publisher.canPublish(player)));
    }

    private CompletableFuture<Void> look(World world) {
        final List<Region> datapoints = MapperFiles.allDatapoints(world);
        CompletableFuture<Void> looked = CompletableFuture.completedFuture(null);
        for (Plot plot : Plots.read(world).getPlots()) {
            looked = looked.thenComposeAsync(earlier -> reader.read(world, plot, datapoints), main)
                    .thenAcceptAsync(content -> Plots.read(world).find(plot.getStructure())
                            // It may have been published since the look began
                            .ifPresent(now -> states.put(now.getStructure(), content.stateOn(now))), main);
        }
        return looked.whenCompleteAsync((done, error) -> {
            looks.remove(world);
            if (error != null) {
                plugin.getSLF4JLogger().error("Could not look at the structures in {}", world.getKey(), error);
            }
        }, main);
    }
}
