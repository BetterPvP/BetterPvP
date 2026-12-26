package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.Region;
import me.mykindos.betterpvp.datapoints.RegionOptions;
import me.mykindos.betterpvp.placedmodel.PlacedModel;
import me.mykindos.betterpvp.structure.BlockLooks;
import me.mykindos.betterpvp.structure.CapturedRegion;
import me.mykindos.betterpvp.structure.Schematic;
import me.mykindos.betterpvp.structure.StructureAnchor;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.util.BlockVector;

/** Reads what stands on a plot. The chunks are copied on the main thread, and the rest happens beside it. */
@Singleton
class PlotReader {

    @Inject
    PlotReader() {
    }

    /** @param datapoints those of the whole world */
    CompletableFuture<PlotContent> read(World world, Plot plot, List<Region> datapoints) {
        final Map<Long, ChunkSnapshot> chunks = new HashMap<>();
        final Map<BlockVector, byte[]> looks = new HashMap<>();
        final List<Region> models = new ArrayList<>();
        CompletableFuture<Void> copied = CompletableFuture.completedFuture(null);
        for (int x = plot.getMinX() >> 4; x <= plot.getMaxX() + 1 >> 4; x++) {
            for (int z = plot.getMinZ() >> 4; z <= plot.getMaxZ() + 1 >> 4; z++) {
                // Right when it is there, since it can be unloaded again
                final CompletableFuture<Void> chunk = world.getChunkAtAsync(x, z).thenAccept(loaded -> {
                    chunks.put(Chunk.getChunkKey(loaded.getX(), loaded.getZ()), loaded.getChunkSnapshot(false, false, false));
                    readLooks(world, plot, loaded, looks);
                    models(loaded, plot).map(PlotReader::datapointOf).forEach(models::add);
                });
                copied = copied.thenCombine(chunk, (earlier, done) -> null);
            }
        }
        return copied.thenApplyAsync(done -> assemble(world, plot, inside(world, plot, datapoints), models, chunks, looks));
    }

    private static void readLooks(World world, Plot plot, Chunk chunk, Map<BlockVector, byte[]> looks) {
        for (BlockState block : chunk.getTileEntities(false)) {
            if (plot.contains(block.getX(), block.getY(), block.getZ())) {
                final byte[] found = BlockLooks.at(world, block.getX(), block.getY(), block.getZ());
                if (found != null) {
                    looks.put(new BlockVector(block.getX(), block.getY(), block.getZ()), found);
                }
            }
        }
    }

    /** The markers of the models on a plot. One right on an outer face counts, so its chunk can be the one beside the plot. */
    static Stream<Entity> models(Chunk chunk, Plot plot) {
        return Arrays.stream(chunk.getEntities()).filter(entity -> PlacedModel.of(entity).isPresent()).filter(entity -> {
            final Location at = entity.getLocation();
            return isWithin(at.getX(), plot.getMinX(), plot.getMaxX()) && isWithin(at.getY(), plot.getMinY(), plot.getMaxY())
                    && isWithin(at.getZ(), plot.getMinZ(), plot.getMaxZ());
        });
    }

    private static boolean isWithin(double at, int firstBlock, int lastBlock) {
        return at >= firstBlock && at <= lastBlock + 1;
    }

    /** A structure file has blocks and datapoints, so a model is a datapoint there. */
    private static Region datapointOf(Entity marker) {
        return new PerspectiveRegion(PlacedModel.DATAPOINT, marker.getLocation(),
                RegionOptions.builder().tags(PlacedModel.of(marker).orElseThrow().toTags()).build());
    }

    private static PlotContent assemble(World world, Plot plot, List<Region> datapoints, List<Region> models, Map<Long, ChunkSnapshot> chunks, Map<BlockVector, byte[]> looks) {
        final Location corner = new Location(world, plot.getMinX(), plot.getMinY(), plot.getMinZ());
        final Optional<Location> marker = StructureAnchor.find(datapoints);
        final Location anchor = marker.orElse(corner);

        final List<Schematic.PlacedBlock> blocks = new ArrayList<>();
        for (int x = plot.getMinX(); x <= plot.getMaxX(); x++) {
            for (int z = plot.getMinZ(); z <= plot.getMaxZ(); z++) {
                final ChunkSnapshot chunk = chunks.get(Chunk.getChunkKey(x >> 4, z >> 4));
                for (int y = plot.getMinY(); y <= plot.getMaxY(); y++) {
                    blocks.add(new Schematic.PlacedBlock(x - plot.getMinX(), y - plot.getMinY(), z - plot.getMinZ(),
                            chunk.getBlockData(x & 15, y, z & 15), looks.get(new BlockVector(x, y, z))));
                }
            }
        }
        return PlotContent.of(new Schematic(plot.getMaxX() - plot.getMinX() + 1, plot.getMaxY() - plot.getMinY() + 1, plot.getMaxZ() - plot.getMinZ() + 1,
                anchor.getBlockX() - plot.getMinX(), anchor.getBlockY() - plot.getMinY(), anchor.getBlockZ() - plot.getMinZ(), blocks,
                Stream.concat(datapoints.stream(), models.stream()).map(datapoint -> CapturedRegion.capture(datapoint, anchor)).toList(), anchor.getYaw()), marker.isPresent());
    }

    /** The datapoints of a plot. One that is only partly on it would be cut off, so it is left out. */
    static List<Region> inside(World world, Plot plot, List<Region> datapoints) {
        final Location corner = new Location(world, plot.getMinX(), plot.getMinY(), plot.getMinZ());
        return datapoints.stream().filter(datapoint -> isInside(CapturedRegion.capture(datapoint, corner), plot)).toList();
    }

    private static boolean isInside(CapturedRegion fromCorner, Plot plot) {
        return fromCorner.getPoints().stream().allMatch(point -> plot.contains(plot.getMinX() + (int) Math.floor(point.getX()),
                plot.getMinY() + (int) Math.floor(point.getY()), plot.getMinZ() + (int) Math.floor(point.getZ())));
    }
}
