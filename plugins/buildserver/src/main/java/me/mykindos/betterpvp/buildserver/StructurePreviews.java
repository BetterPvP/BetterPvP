package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import me.mykindos.betterpvp.buildmod.protocol.StructureBlocks;
import me.mykindos.betterpvp.structure.Schematic;
import me.mykindos.betterpvp.structure.SchematicFormat;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.Messenger;
import org.jetbrains.annotations.Nullable;

/** Gives the mod the structures that game servers have, to show them at the datapoints that place them. */
@Singleton
class StructurePreviews {

    /** The packed blocks of the largest message, with room for the names of the blocks. */
    private static final int LONGEST = Messenger.MAX_MESSAGE_SIZE * 3 / 4;

    private final BuildServerPlugin plugin;
    private final AssetStore store;
    private final AssetNames names;
    private final SchematicFormat format;
    private final Executor main;
    /** The structures of each version, by its id. The asset store charges for downloads, so each is loaded once. */
    private final Map<String, CompletableFuture<Map<String, StructureBlocks>>> versions = new ConcurrentHashMap<>();

    @Inject
    StructurePreviews(BuildServerPlugin plugin, AssetStore store, AssetNames names, SchematicFormat format) {
        this.plugin = plugin;
        this.store = store;
        this.names = names;
        this.format = format;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
    }

    /** Sends nothing when game servers don't have it. */
    void send(Player player, String structure) {
        // The names that were read last still work when the asset store doesn't
        names.refresh().exceptionally(error -> null).thenCompose(known -> find(structure)).thenAcceptAsync(blocks -> {
            if (blocks != null) {
                ModMessages.send(plugin, player, blocks);
            }
        }, main);
    }

    private CompletableFuture<@Nullable StructureBlocks> find(String structure) {
        final AssetVersion version = names.versionOf(structure).orElse(null);
        if (version == null) {
            return CompletableFuture.completedFuture(null);
        }
        return versions.computeIfAbsent(version.getId(), id -> load(version)).thenApply(read -> read.get(structure)).exceptionally(error -> {
            plugin.getSLF4JLogger().error("Could not read the blocks of {}", structure, error);
            versions.remove(version.getId());
            return null;
        });
    }

    private CompletableFuture<Map<String, StructureBlocks>> load(AssetVersion version) {
        final Path folder = plugin.getDataPath().resolve("previews").resolve(version.getId());
        return store.load(version, folder).thenApply(done -> {
            final Map<String, StructureBlocks> structures = new HashMap<>();
            try {
                for (Map.Entry<String, Path> file : StructureWorlds.files(folder, version.getAsset()).entrySet()) {
                    read(file.getKey(), file.getValue()).ifPresent(blocks -> structures.put(file.getKey(), blocks));
                }
                Folders.delete(folder);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
            return structures;
        });
    }

    /** Empty when it can't be shown, so that one broken file doesn't hide the others or get them downloaded again. */
    private Optional<StructureBlocks> read(String structure, Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            final Schematic schematic = format.read(in);
            if ((long) schematic.getWidth() * schematic.getHeight() * schematic.getLength() <= StructureBlocks.LARGEST) {
                final StructureBlocks blocks = blocksOf(structure, schematic);
                if (blocks.getBlocks().length() <= LONGEST) {
                    return Optional.of(blocks);
                }
            }
            plugin.getSLF4JLogger().warn("{} is too large to show in the build mod", structure);
        } catch (IOException | RuntimeException e) {
            plugin.getSLF4JLogger().error("Could not read {}", structure, e);
        }
        return Optional.empty();
    }

    private static StructureBlocks blocksOf(String structure, Schematic schematic) {
        final List<String> palette = new ArrayList<>();
        final Map<String, Integer> places = new HashMap<>();
        final short[] blocks = new short[schematic.getWidth() * schematic.getHeight() * schematic.getLength()];
        for (Schematic.PlacedBlock block : schematic.getBlocks()) {
            if (!block.getData().getMaterial().isAir()) {
                final int place = places.computeIfAbsent(block.getData().getAsString(), data -> {
                    palette.add(data);
                    return palette.size();
                });
                blocks[block.getX() + schematic.getWidth() * (block.getZ() + schematic.getLength() * block.getY())] = (short) place;
            }
        }
        return new StructureBlocks(structure, schematic.getWidth(), schematic.getHeight(), schematic.getLength(),
                schematic.getAnchorX(), schematic.getAnchorY(), schematic.getAnchorZ(), schematic.getAnchorYaw(), palette, StructureBlocks.pack(blocks));
    }
}
