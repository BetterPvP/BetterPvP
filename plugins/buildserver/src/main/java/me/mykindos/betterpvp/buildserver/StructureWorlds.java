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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.Region;
import me.mykindos.betterpvp.placedmodel.PlacedModel;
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
import org.bukkit.entity.Entity;

/**
 * The builds that hold a set of structures, each on a plot of its own on flat grass. Structures that game servers have and
 * the world doesn't get their plot when the world is opened.
 */
@Singleton
class StructureWorlds {

    /** The lowest height above the grass. */
    static final int GROUND = 64;
    /** How many blocks the ground is deep. */
    private static final int LAYERS = 128;
    static final String FILE_END = ".structure";
    /** The stages of a building in order, 10 after 9. */
    private static final Comparator<String> BY_STAGE = Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder());

    private final BuildServerPlugin plugin;
    private final AssetStore store;
    private final LivePlaces live;
    private final SchematicFormat format;
    private final PlotReader reader;
    private final Executor main;
    private final List<StructureSet> sets;

    @Inject
    StructureWorlds(BuildServerPlugin plugin, AssetStore store, LivePlaces live, SchematicFormat format, PlotReader reader) {
        this.plugin = plugin;
        this.store = store;
        this.live = live;
        this.format = format;
        this.reader = reader;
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

    Optional<StructureSet> find(World world) {
        return BuildNames.of(world).flatMap(this::find);
    }

    /** Remembers what is published now. The world is saved with its build. */
    void published(World world, List<Plot> published) {
        final Plots plots = Plots.read(world);
        for (Plot now : published) {
            plots.getPlots().replaceAll(plot -> plot.getStructure().equals(now.getStructure())
                    ? plot.withPublished(now.getPublished()).withFile(now.getFile()) : plot);
        }
        plots.write(world);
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
            final Map<String, String> handled = Plots.read(world).getVersions();
            CompletableFuture<Void> added = CompletableFuture.completedFuture(null);
            for (AssetVersion version : live.getStructures().stream().sorted(Comparator.comparing(AssetVersion::getAsset)).toList()) {
                if (set.groupOf(version.getAsset()).isPresent() && !version.getId().equals(handled.get(version.getAsset()))) {
                    added = added.thenCompose(earlier -> add(world, set, version)).exceptionally(error -> {
                        plugin.getSLF4JLogger().error("Could not place {}", version.getAsset(), error);
                        return null;
                    });
                }
            }
            return added;
        }, main);
    }

    private CompletableFuture<Void> add(World world, StructureSet set, AssetVersion version) {
        final Path folder = plugin.getDataPath().resolve("structures");
        return store.load(version, folder).thenApply(done -> readAll(folder, version.getAsset())).thenComposeAsync(structures -> {
            CompletableFuture<Void> placed = CompletableFuture.completedFuture(null);
            for (Map.Entry<Plot, Schematic> structure : structures.entrySet()) {
                // Each in a tick of its own, since a large one takes a while
                placed = placed.thenComposeAsync(earlier -> update(world, set, structure.getKey(), structure.getValue()), main);
            }
            return placed.thenRunAsync(() -> {
                // Read again after every wait, since a publish from before can still finish
                final Plots plots = Plots.read(world);
                plots.getVersions().put(version.getAsset(), version.getId());
                plots.write(world);
            }, main);
        }, main);
    }

    /** Places a structure, also over the one on its plot when another was published from somewhere else. A plot with changes stays as it is. */
    private CompletableFuture<Void> update(World world, StructureSet set, Plot wanted, Schematic schematic) {
        final Plots plots = Plots.read(world);
        final Optional<Plot> found = plots.find(wanted.getStructure());
        if (found.isEmpty()) {
            return place(world, plots, plots.place(set, wanted), schematic);
        }
        final Plot old = found.get();
        if (Objects.equals(wanted.getFile(), old.getFile())) {
            return CompletableFuture.completedFuture(null);
        }
        return reader.read(world, old, BuildDatapoints.allDatapoints(world)).thenComposeAsync(content -> {
            if (!content.getHash().equals(old.getPublished())) {
                // It differs from what is live now, also once its changes are undone
                published(world, List.of(old.withPublished(Plot.OUTDATED)));
                return CompletableFuture.completedFuture(null);
            }
            final Plots left = remove(world, old);
            final Plot same = wanted.moveTo(old.getMinX(), old.getMinZ());
            return place(world, left, left.hasRoomFor(same) ? same : left.place(set, wanted), schematic);
        }, main);
    }

    /** Answers the plots that are left. */
    private static Plots remove(World world, Plot plot) {
        try {
            BuildDatapoints.removeDatapoints(world, plot);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        clear(world, plot);
        final Plots plots = Plots.read(world);
        plots.getPlots().removeIf(other -> other.getStructure().equals(plot.getStructure()));
        plots.write(world);
        return plots;
    }

    /** The file of each structure in the folder of an asset. Game servers put them in the folder that the asset is in. */
    static Map<String, Path> files(Path folder, String asset) throws IOException {
        final String parent = asset.substring(0, asset.lastIndexOf('/') + 1);
        final Map<String, Path> files = new HashMap<>();
        for (Path file : Folders.files(folder)) {
            final String name = file.getFileName().toString();
            if (file.getParent().equals(folder) && name.endsWith(FILE_END)) {
                files.put(parent + name.substring(0, name.length() - FILE_END.length()), file);
            }
        }
        return files;
    }

    /** The structures of an asset, and the size of plot that each needs. */
    private Map<Plot, Schematic> readAll(Path folder, String asset) {
        final Map<Plot, Schematic> structures = new TreeMap<>(Comparator.comparing(Plot::getStructure, BY_STAGE));
        try {
            for (Map.Entry<String, Path> file : files(folder, asset).entrySet()) {
                try (InputStream in = Files.newInputStream(file.getValue())) {
                    final Schematic schematic = format.read(in);
                    structures.put(sizeOf(file.getKey(), asset, schematic).withFile(Folders.hash(file.getValue())), schematic);
                }
            }
            Folders.delete(folder);
        } catch (IOException e) {
            throw new CompletionException(e);
        }
        return structures;
    }

    /** A plot in the corner of the world. The block of the anchor stands on the ground, like it does in a camp. */
    private static Plot sizeOf(String structure, String asset, Schematic schematic) {
        final int minY = GROUND - Math.clamp(schematic.getAnchorY(), 0, LAYERS - 1);
        return new Plot(structure, asset, 0, minY, 0, schematic.getWidth() - 1, minY + schematic.getHeight() - 1, schematic.getLength() - 1, null, null);
    }

    private CompletableFuture<Void> place(World world, Plots plots, Plot plot, Schematic schematic) {
        try {
            removeModels(world, plot);
            putBlocks(world, plot, schematic);
            final Location anchor = new Location(world, plot.getMinX() + schematic.getAnchorX(), plot.getMinY() + schematic.getAnchorY(),
                    plot.getMinZ() + schematic.getAnchorZ());
            final Map<Boolean, List<Region>> datapoints = schematic.getRegions().stream().map(region -> region.rebuild(anchor, 0))
                    .collect(Collectors.partitioningBy(datapoint -> datapoint.getName().equals(PlacedModel.DATAPOINT)));
            datapoints.get(true).forEach(model -> PlacedModel.ofTags(model.getOptions().getTags()).orElseThrow().place(((PerspectiveRegion) model).getLocation()));
            // Last, since clearing the plot leaves datapoints
            BuildDatapoints.addDatapoints(world, datapoints.get(false));
        } catch (IOException | RuntimeException e) {
            clear(world, plot);
            throw new CompletionException(e);
        }
        plots.getPlots().add(plot);
        plots.write(world);
        return reader.read(world, plot, BuildDatapoints.allDatapoints(world))
                .thenAcceptAsync(content -> published(world, List.of(plot.withPublished(content.getHash()))), main);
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
        removeModels(world, plot);
        for (int x = plot.getMinX(); x <= plot.getMaxX(); x++) {
            for (int y = plot.getMinY(); y <= plot.getMaxY(); y++) {
                for (int z = plot.getMinZ(); z <= plot.getMaxZ(); z++) {
                    world.getBlockAt(x, y, z).setType(groundAt(y), false);
                }
            }
        }
    }

    private static void removeModels(World world, Plot plot) {
        for (int x = plot.getMinX() >> 4; x <= plot.getMaxX() + 1 >> 4; x++) {
            for (int z = plot.getMinZ() >> 4; z <= plot.getMaxZ() + 1 >> 4; z++) {
                PlotReader.models(world.getChunkAt(x, z), plot).forEach(Entity::remove);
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
}
