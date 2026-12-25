package me.mykindos.betterpvp.buildserver;

import com.google.gson.Gson;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import me.mykindos.betterpvp.structure.BlockLooks;
import me.mykindos.betterpvp.structure.Schematic;
import me.mykindos.betterpvp.structure.SchematicFormat;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;

/**
 * The builds that hold a set of structures, each on a plot of its own on flat grass. Structures that game servers have and
 * the world doesn't get their plot when the world is opened.
 */
@Singleton
class StructureWorlds {

    /** The lowest height above the grass. */
    static final int GROUND = 64;
    private static final String FILE_END = ".structure";
    /** The stages of a building in order, 10 after 9. */
    private static final Comparator<String> BY_STAGE = Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder());

    private final BuildServerPlugin plugin;
    private final AssetStore store;
    private final LivePlaces live;
    private final SchematicFormat format;
    private final Executor main;
    private final List<StructureSet> sets;

    @Inject
    StructureWorlds(BuildServerPlugin plugin, AssetStore store, LivePlaces live, SchematicFormat format) {
        this.plugin = plugin;
        this.store = store;
        this.live = live;
        this.format = format;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
        this.sets = readSets();
    }

    private static List<StructureSet> readSets() {
        try (Reader file = new InputStreamReader(StructureWorlds.class.getResourceAsStream("/structure-sets.json"), StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(file, StructureSet[].class));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The set whose world a build is. */
    Optional<StructureSet> find(String build) {
        return sets.stream().filter(set -> set.getName().equals(build)).findAny();
    }

    Set<String> getNames() {
        return sets.stream().map(StructureSet::getName).collect(Collectors.toUnmodifiableSet());
    }

    World load(NamespacedKey key) {
        return plugin.getServer().createWorld(new WorldCreator(key)
                .type(WorldType.FLAT)
                .generatorSettings("""
                        {"layers":[{"block":"minecraft:stone","height":124},{"block":"minecraft:dirt","height":3},\
                        {"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains"}""")
                .generateStructures(false));
    }

    World create(NamespacedKey key) {
        final World world = load(key);
        VoidWorld.calm(world);
        // Grass that spreads or leaves that fall would count as a change to a structure
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setSpawnLocation(new Location(world, 0.5, GROUND, -Plots.GAP + 0.5));
        return world;
    }

    /** Puts every structure without a plot on one. A structure that fails doesn't keep the world closed, and is tried again the next time. */
    CompletableFuture<Void> addMissing(World world, StructureSet set) {
        // Builds open without the asset store too, though without what is new in it
        final CompletableFuture<Void> known = live.refresh().exceptionally(error -> null)
                .completeOnTimeout(null, LivePlaces.LONGEST_WAIT.toSeconds(), TimeUnit.SECONDS);
        return known.thenComposeAsync(read -> {
            final Plots plots = read(world);
            CompletableFuture<Void> added = CompletableFuture.completedFuture(null);
            for (AssetVersion version : live.getStructures().stream().sorted(Comparator.comparing(AssetVersion::getAsset)).toList()) {
                if (set.groupOf(version.getAsset()).isPresent() && !version.getId().equals(plots.getVersions().get(version.getAsset()))) {
                    added = added.thenCompose(earlier -> add(world, set, plots, version)).exceptionally(error -> {
                        plugin.getSLF4JLogger().error("Could not place {}", version.getAsset(), error);
                        return null;
                    });
                }
            }
            return added;
        }, main);
    }

    private CompletableFuture<Void> add(World world, StructureSet set, Plots plots, AssetVersion version) {
        final Path folder = plugin.getDataPath().resolve("structures");
        return store.load(version, folder).thenApply(done -> readAll(folder, version.getAsset())).thenComposeAsync(structures -> {
            CompletableFuture<Void> placed = CompletableFuture.completedFuture(null);
            for (Map.Entry<String, Schematic> structure : structures.entrySet()) {
                if (!plots.has(structure.getKey())) {
                    // Each in a tick of its own, since a large one takes a while
                    placed = placed.thenRunAsync(() -> place(world, set, plots, structure.getKey(), version.getAsset(), structure.getValue()), main);
                }
            }
            return placed.thenRunAsync(() -> finish(world, plots, version), main);
        }, main);
    }

    /** The structures of an asset. Game servers put its files in the folder that the asset is in. */
    private Map<String, Schematic> readAll(Path folder, String asset) {
        final Map<String, Schematic> structures = new TreeMap<>(BY_STAGE);
        final String parent = asset.substring(0, asset.lastIndexOf('/') + 1);
        try {
            for (Path file : Folders.files(folder)) {
                final String name = file.getFileName().toString();
                if (file.getParent().equals(folder) && name.endsWith(FILE_END)) {
                    try (InputStream in = Files.newInputStream(file)) {
                        structures.put(parent + name.substring(0, name.length() - FILE_END.length()), format.read(in));
                    }
                }
            }
            Folders.delete(folder);
        } catch (IOException e) {
            throw new CompletionException(e);
        }
        return structures;
    }

    private void place(World world, StructureSet set, Plots plots, String structure, String asset, Schematic schematic) {
        // The block of the anchor stands on the ground, like it does in a camp
        final int below = Math.clamp(schematic.getAnchorY(), 0, GROUND - world.getMinHeight() - 1);
        final Plot plot = plots.place(set, structure, asset, GROUND - below, schematic.getWidth(), schematic.getHeight(), schematic.getLength());
        try {
            putBlocks(world, plot, schematic);
            final Location anchor = new Location(world, plot.getMinX() + schematic.getAnchorX(), plot.getMinY() + schematic.getAnchorY(),
                    plot.getMinZ() + schematic.getAnchorZ());
            MapperFiles.addDatapoints(world, schematic.getRegions().stream().map(region -> region.rebuild(anchor, 0)).toList());
        } catch (IOException | RuntimeException e) {
            clear(world, plot);
            throw new CompletionException(e);
        }
        plots.getPlots().add(plot);
        write(world, plots);
    }

    private static void putBlocks(World world, Plot plot, Schematic schematic) {
        for (Schematic.PlacedBlock block : schematic.getBlocks()) {
            final int x = plot.getMinX() + block.getX();
            final int y = plot.getMinY() + block.getY();
            final int z = plot.getMinZ() + block.getZ();
            world.getBlockAt(x, y, z).setBlockData(block.getData(), false);
            if (block.getLooks() != null) {
                BlockLooks.apply(world, new Schematic.PlacedBlock(x, y, z, block.getData(), block.getLooks()));
            }
        }
    }

    /** Makes the box of a plot flat grass again. */
    private static void clear(World world, Plot plot) {
        for (int x = plot.getMinX(); x <= plot.getMaxX(); x++) {
            for (int y = plot.getMinY(); y <= plot.getMaxY(); y++) {
                for (int z = plot.getMinZ(); z <= plot.getMaxZ(); z++) {
                    world.getBlockAt(x, y, z).setType(groundAt(y), false);
                }
            }
        }
    }

    /** What the generator puts at a height. */
    private static Material groundAt(int y) {
        if (y >= GROUND) {
            return Material.AIR;
        }
        if (y == GROUND - 1) {
            return Material.GRASS_BLOCK;
        }
        return y >= GROUND - 4 ? Material.DIRT : Material.STONE;
    }

    private static Plots read(World world) {
        try {
            return Plots.read(world);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Has the version left alone from now on. */
    private static void finish(World world, Plots plots, AssetVersion version) {
        plots.getVersions().put(version.getAsset(), version.getId());
        write(world, plots);
    }

    private static void write(World world, Plots plots) {
        try {
            Files.createDirectories(world.getWorldPath());
            plots.write(world);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
