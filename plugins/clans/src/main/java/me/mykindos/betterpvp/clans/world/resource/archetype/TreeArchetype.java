package me.mykindos.betterpvp.clans.world.resource.archetype;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Value;
import me.mykindos.betterpvp.clans.world.resource.ResourceArchetype;
import me.mykindos.betterpvp.clans.world.resource.ResourceLoot;
import me.mykindos.betterpvp.clans.world.resource.ResourceNodeDefinition;
import me.mykindos.betterpvp.clans.world.resource.ResourceNodeProp;
import me.mykindos.betterpvp.clans.world.resource.Respawn;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.block.BlockBreaks;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.world.schematic.BlockBatchStore;
import me.mykindos.betterpvp.core.world.schematic.SchematicPlacement;
import me.mykindos.betterpvp.core.world.schematic.SchematicRenderer;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import me.mykindos.betterpvp.core.world.zone.ZoneInteraction;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.Region;
import me.mykindos.betterpvp.structure.Schematic;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tree-felling archetype. A tree is a {@link PerspectiveRegion} marker: its location is the paste <em>anchor</em> and
 * its yaw (snapped to 90°) the rotation. The standing tree and the fell stages are authored schematics — the
 * standing schematic's {@code //copy} origin lands on the marker, so the author controls exactly which block sits
 * there and the whole tree rotates to the marker's facing.
 * <p>
 * Each {@link #onHarvest} hit counts toward {@code tree.hits}; the final hit animates the fell stages (last = stump)
 * and rolls the loot table. Frames are applied non-destructively — each is overlaid with {@link
 * SchematicRenderer#paste} ({@code //paste -a}, solid blocks only) and the previous frame is backed out with
 * {@link SchematicRenderer#restore} ({@code //undo}) before the next is shown, so surrounding decoration is never
 * touched and exiting a frame restores exactly what it overwrote. For a respawning tree, the delay elapsed the stump
 * is undone and the standing schematic re-placed. Every fell frame's undo is mirrored to a {@link BlockBatchStore},
 * keyed by (world, region): a fresh activation restores whatever fell frame a previous run left showing — a graceful
 * stop, or a crash mid-animation — reverting the debris to bare ground before standing goes back down, then the record
 * is cleared once standing is placed. Standing's own cells were air, so re-airing them (config-derived) fells the tree
 * cleanly even after a restart while it stood. A one-shot node (`respawn: none`) never re-places standing, so its
 * final frame's record is left in place instead of being cleared — {@link #onActivate} reads its presence as proof
 * the tree was already felled and leaves the stump standing rather than resurrecting the tree.
 */
@Singleton
@CustomLog
public class TreeArchetype implements ResourceArchetype {

    private final Core core;
    private final ResourceLoot loot;
    private final SchematicService schematicService;
    private final SchematicRenderer renderer;
    private final BlockBatchStore frameStore;
    private final ClientManager clientManager;

    private final Map<PlacementKey, TreePlacement> placements = new ConcurrentHashMap<>();
    private final Map<Integer, TreeRuntime> trees = new ConcurrentHashMap<>();

    @Inject
    TreeArchetype(@NotNull Core core, @NotNull ResourceLoot loot, @NotNull SchematicService schematicService,
                  @NotNull SchematicRenderer renderer, @NotNull BlockBatchStore frameStore,
                  @NotNull ClientManager clientManager) {
        this.core = core;
        this.loot = loot;
        this.schematicService = schematicService;
        this.renderer = renderer;
        this.frameStore = frameStore;
        this.clientManager = clientManager;
    }

    @Override
    public @NotNull String id() {
        return "tree";
    }

    @Override
    public @NotNull Region.RegionType regionType() {
        return Region.RegionType.PERSPECTIVE;
    }

    @Override
    public @NotNull CuboidRegion zoneBounds(@NotNull ResourceNodeDefinition definition, @NotNull Region region) {
        return prepare(definition, (PerspectiveRegion) region).bounds;
    }

    @Override
    public void onActivate(@NotNull ResourceNodeProp node) {
        final TreePlacement placement = prepare(node.getDefinition(), (PerspectiveRegion) node.getRegion());
        final TreeRuntime runtime = new TreeRuntime(placement);
        final World world = placement.anchor.getWorld();
        final boolean harvested = node.getDefinition().isOneShot() && world != null
                && !placement.stages.isEmpty() && frameStore.get(placement.regionId, world.getName()).isPresent();
        if (harvested) {
            // A one-shot tree already felled in a previous run: re-paste the stump — onDeactivate reverted whatever
            // frame was showing before shutdown/reload — instead of standing, so a reload never resurrects a
            // harvested island tree. The record is keyed by (world, region), so a cloned world never inherits
            // another world's felled state.
            runtime.felled = true;
            showFrame(runtime, world, placement.stages.get(placement.stages.size() - 1), runtime.animationGeneration);
        } else {
            placeStanding(runtime, true);
        }
        trees.put(node.getId(), runtime);
    }

    @Override
    public void onDeactivate(@NotNull ResourceNodeProp node) {
        final TreeRuntime runtime = trees.remove(node.getId());
        if (runtime != null) {
            runtime.animationGeneration++; // abort any fell frames still queued for this tree
            final Location anchor = runtime.placement.anchor;
            final World anchorWorld = anchor.getWorld();
            placements.remove(new PlacementKey(anchorWorld.getName(), runtime.placement.regionId));

            renderer.restore(anchorWorld, runtime.currentUndo);
        }
    }

    @Override
    public boolean onHarvest(@NotNull ResourceNodeProp node, @NotNull Player player, @Nullable Block block,
                             @NotNull ZoneInteraction interaction) {
        if (interaction != ZoneInteraction.BREAK) {
            return false;
        }
        final TreeRuntime runtime = trees.get(node.getId());
        if (runtime == null) {
            return false;
        }

        if (runtime.felled) {
            for (Schematic.PlacedBlock placedBlock : runtime.currentUndo) {
                if (placedBlock.getX() == block.getX() && placedBlock.getY() == block.getY() && placedBlock.getZ() == block.getZ()) {
                    return true; // this block is already air in the current frame, so the hit doesn't count
                }
            }
        }

        // Only the tree's own schematic cells fell it: a hit on terrain or decoration that merely shares the tree's
        // bounding box is ignored, so the player must actually mine the trunk/canopy.
        if (block == null || !runtime.placement.footprint.contains(pack(block.getX(), block.getY(), block.getZ()))) {
            return false;
        }

        runtime.hitCount++;
        if (runtime.hitCount < runtime.placement.hits) {
            return true; // consume the hit; the tree stands until the final blow
        }

        fell(runtime);
        final String lootTable = node.getDefinition().getLootTable();
        if (lootTable != null) {
            loot.award(lootTable, player, runtime.placement.anchor.clone());
        }
        runtime.hitCount = 0;
        return true;
    }

    @Override
    public void tick(@NotNull ResourceNodeProp node) {
        final TreeRuntime runtime = trees.get(node.getId());
        if (runtime == null || !runtime.felled || runtime.placement.standing == null) {
            return;
        }
        if (node.getDefinition().isOneShot()) {
            return; // a one-shot tree stays felled forever - it never regrows
        }
        if (!Respawn.isReady(runtime.felledAtMs, node.getDefinition().getRespawnSeconds(), 1.0, System.currentTimeMillis())) {
            return;
        }
        placeStanding(runtime, false);
    }

    /**
     * Places the standing tree and clears the node's cache entry — standing is the resting state, so (like the ore
     * store) nothing is persisted for it. On activation ({@code clearLeftover}) a previous run may have left a fell
     * frame pasted (a graceful stop, or a crash mid-animation): its persisted undo — the terrain each fell cell
     * overwrote — is restored first, reverting the debris to bare ground; on respawn the stump is undone from the
     * in-memory undo instead. Standing is laid down with {@link SchematicRenderer#paste} (solid blocks only,
     * decoration untouched); its own cells sat in air, so {@link TreePlacement#standingUndo} (config-derived air) is what
     * later fells it — no per-standing capture is kept. No-op without a loadable standing schematic.
     */
    private void placeStanding(@NotNull TreeRuntime runtime, boolean clearLeftover) {
        final TreePlacement placement = runtime.placement;
        if (placement.standing == null) {
            return;
        }
        final World world = placement.anchor.getWorld();
        if (world == null) {
            return;
        }
        runtime.animationGeneration++; // supersede any fell frames still scheduled
        final List<Schematic.PlacedBlock> leftover = clearLeftover
                ? frameStore.get(placement.regionId, world.getName()).map(BlockBatchStore.Batch::getBlocks).orElse(List.of())
                : runtime.currentUndo;
        renderer.restore(world, leftover);
        renderer.paste(SchematicPlacement.of(placement.standing, placement.anchor, placement.quarterTurns));
        runtime.currentUndo = placement.standingUndo;
        frameStore.clear(placement.regionId, world.getName()); // standing is the resting state — cache nothing, matching the ore store
        runtime.felled = false;

        // cues
        new SoundEffect(Sound.BLOCK_CHEST_OPEN, 0f, 1.3f).play(runtime.placement.anchor);
        new SoundEffect(Sound.ENTITY_PLAYER_LEVELUP, 1.5f, 1.3f).play(runtime.placement.anchor);

        // get center location
        final double width = placement.standing.getWidth();
        final double height = placement.standing.getHeight();
        final Location center = placement.anchor.clone().add(0, height / 2, 0);

        // play particles
        Particle.ITEM_SLIME.builder()
                .location(center)
                .offset(width / 2, height / 2, width / 2)
                .count(200)
                .speed(0.1)
                .receivers(60)
                .spawn();
    }

    /**
     * Animates the fell: stage {@code i} is shown after {@code stageDelay × i} ticks by undoing the frame currently on
     * screen and overlaying the next (solid blocks only). A per-runtime generation, captured when the fell starts, lets
     * any respawn / deactivate / re-fell that bumps it abort frames still queued.
     * <p>
     * The last frame's undo, recorded via {@link #recordFrame} like every other frame, is left in {@link #frameStore}
     * rather than cleared. For a normal tree that record is transient — {@link #placeStanding} clears it on the next
     * respawn. For a one-shot tree it never respawns, so the record simply persists as the "already felled" marker
     * {@link #onActivate} checks for on the next node load.
     */
    private void fell(@NotNull TreeRuntime runtime) {
        runtime.felled = true;
        runtime.felledAtMs = System.currentTimeMillis();
        final TreePlacement placement = runtime.placement;
        final World world = placement.anchor.getWorld();
        final List<Schematic> stages = placement.stages;
        if (world == null || stages.isEmpty()) {
            return;
        }

        final long generation = ++runtime.animationGeneration;
        UtilServer.repeatTask(core, run -> {
            final Schematic stage = stages.get(run);
            showFrame(runtime, world, stage, generation);

            boolean isLast = run == stages.size() - 1;
            if (isLast) {
                new SoundEffect(Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0f, 1.3f).play(runtime.placement.anchor);
            } else {
                new SoundEffect(Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, 0f, 1.3f).play(runtime.placement.anchor);
            }
            return true;
        }, stages.size(), placement.stageDelay);
    }

    /** Shows one fell frame: undo the frame on screen, then overlay this one — unless a newer sequence superseded us. */
    private void showFrame(@NotNull TreeRuntime runtime, @NotNull World world, @NotNull Schematic frame, long generation) {
        if (runtime.animationGeneration != generation) {
            return;
        }
        for (Schematic.PlacedBlock placedBlock : runtime.currentUndo) {
            if (Math.random() < 0.9) {
                continue;
            }
            Block block = world.getBlockAt(placedBlock.getX(), placedBlock.getY(), placedBlock.getZ());
            final BlockData data = block.getBlockData();
            BlockBreaks.playBlockEffect(block, data);
        }
        renderer.restore(world, runtime.currentUndo);
        recordFrame(runtime, world, renderer.paste(
                SchematicPlacement.of(frame, runtime.placement.anchor, runtime.placement.quarterTurns)));
    }

    /**
     * Records the undo for the frame now displayed, both in memory (to back it out at the next transition) and on disk
     * (so a restart can back out whatever frame was showing without airing the footprint and erasing decoration).
     */
    private void recordFrame(@NotNull TreeRuntime runtime, @NotNull World world, @NotNull List<Schematic.PlacedBlock> undo) {
        runtime.currentUndo = undo;
        frameStore.save(runtime.placement.regionId, world.getName(), undo);
    }

    private @NotNull TreePlacement prepare(@NotNull ResourceNodeDefinition definition, @NotNull PerspectiveRegion marker) {
        final PlacementKey key = new PlacementKey(marker.getWorld().getName(), marker.getId());
        return placements.computeIfAbsent(key, k -> compute(definition, marker));
    }

    private @NotNull TreePlacement compute(@NotNull ResourceNodeDefinition definition, @NotNull PerspectiveRegion marker) {
        final ConfigurationSection section = definition.getArchetypeSection();
        final int hits = section == null ? 3 : section.getInt("hits", 3);
        final long stageDelay = section == null ? 6L : section.getLong("stageDelay", 6L);
        final String standingName = section == null ? null : section.getString("standing");
        final List<String> stageNames = section == null ? List.of() : section.getStringList("stages");

        final World world = marker.getWorld();
        final Location raw = marker.getLocation();
        final Location anchor = new Location(world, raw.getX(), raw.getY(), raw.getZ());
        // Two corrections fold into this. (1) Minecraft yaw turns clockwise (S→W→N→E as yaw rises) but
        // BlockTransform.rotateBlock turns counter-clockwise, so the yaw step is negated. (2) Spigot stores the
        // perspective yaw a quarter-turn off the client facing, so a west-facing marker (the as-authored orientation)
        // must land on zero turns — the +1 phase constant. Net: a marker facing the way the schematic was saved pastes
        // it unrotated, and turning the marker turns the tree the same way.
        final int quarterTurns = Math.floorMod(1 - Math.round(marker.getYaw() / 90f), 4);

        final Schematic standing = standingName == null ? null : schematicService.load(standingName).orElse(null);
        if (standing == null) {
            throw new IllegalStateException("Tree node '" + definition.getId() + "' has no loadable 'tree.standing' schematic");
        }

        final List<Schematic> stages = new ArrayList<>();
        for (String name : stageNames) {
            final Optional<Schematic> stage = schematicService.load(name);
            if (stage.isEmpty()) {
                log.warn("Tree node '{}' is missing fell stage schematic '{}'", definition.getId(), name).submit();
            } else {
                stages.add(stage.get());
            }
        }

        final CuboidRegion bounds = computeBounds(definition, marker, standing, stages, anchor, quarterTurns, world);
        // One walk of standing's solid cells, exactly as the paste places them, yields both the felling footprint (which
        // blocks a hit may break) and the config-derived undo that fells the tree by re-airing those cells. They were
        // air before the tree, so standing caches nothing.
        final BlockData air = Material.AIR.createBlockData();
        final Set<Long> footprint = new HashSet<>();
        final List<Schematic.PlacedBlock> standingUndo = new ArrayList<>();
        for (Schematic.PlacedBlock cell : SchematicPlacement.of(standing, anchor, quarterTurns).getBlocks()) {
            footprint.add(pack(cell.getX(), cell.getY(), cell.getZ()));
            standingUndo.add(new Schematic.PlacedBlock(cell.getX(), cell.getY(), cell.getZ(), air));
        }
        return new TreePlacement(marker.getId(), standing, stages, anchor, quarterTurns, hits, stageDelay, bounds,
                footprint, standingUndo);
    }

    /** Packs a block coordinate into a single long key for footprint membership tests (matches OreArchetype's scheme). */
    private static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    private @NotNull CuboidRegion computeBounds(@NotNull ResourceNodeDefinition definition, @NotNull PerspectiveRegion marker,
                                                @NotNull Schematic standing, @NotNull List<Schematic> stages,
                                                @NotNull Location anchor, int quarterTurns, @NotNull World world) {
        // The zone must cover every block any animation frame can occupy, not just the standing tree: a fell stage drops
        // the trunk and canopy across the ground, reaching well past the standing footprint. Were the zone bounded by the
        // standing box alone, that debris would lie outside the gate and ResourceNodeRule would never deny breaking it —
        // so the box is the union of the standing schematic and every fell stage.
        final BoundingBox box = SchematicPlacement.of(standing, anchor, quarterTurns).blockBounds();
        for (Schematic stage : stages) {
            box.union(SchematicPlacement.of(stage, anchor, quarterTurns).blockBounds());
        }
        // The cuboid's corners are the blocks at each end, while the box spans whole blocks and so ends one past them.
        final Location min = new Location(world, box.getMinX(), box.getMinY(), box.getMinZ());
        final Location max = new Location(world, box.getMaxX() - 1, box.getMaxY() - 1, box.getMaxZ() - 1);
        return new CuboidRegion("tree_" + marker.getId(), min, max);
    }

    /**
     * Identifies a tree marker by world and Mapper region id. A world cloned at runtime from a template carries the
     * template's {@code dataPoints.json}, so its markers share the template's region ids — the world qualifies the id
     * so a placement in one world is never resolved from another's cache entry.
     */
    @Value
    private static class PlacementKey {
        String world;
        UUID regionId;
    }

    /** Static placement for a tree marker: its schematics, anchor, rotation and the gate-zone footprint. */
    private static final class TreePlacement {
        private final UUID regionId;
        private final @Nullable Schematic standing;
        private final List<Schematic> stages;
        private final Location anchor;
        private final int quarterTurns;
        private final int hits;
        private final long stageDelay;
        private final CuboidRegion bounds;
        /** Packed absolute coordinates of the standing schematic's solid cells — the only blocks a hit may fell. */
        private final Set<Long> footprint;
        /** Config-derived undo that fells the tree: standing's solid cells set to air (they occupied air before it). */
        private final List<Schematic.PlacedBlock> standingUndo;

        private TreePlacement(UUID regionId, @Nullable Schematic standing, List<Schematic> stages, Location anchor,
                              int quarterTurns, int hits, long stageDelay, CuboidRegion bounds, Set<Long> footprint,
                              List<Schematic.PlacedBlock> standingUndo) {
            this.regionId = regionId;
            this.standing = standing;
            this.stages = stages;
            this.anchor = anchor;
            this.quarterTurns = quarterTurns;
            this.hits = hits;
            this.stageDelay = stageDelay;
            this.bounds = bounds;
            this.footprint = footprint;
            this.standingUndo = standingUndo;
        }
    }

    /** Per-node runtime: hit progress, felled/respawn bookkeeping, and the undo for the frame currently shown. */
    private static final class TreeRuntime {
        private final TreePlacement placement;
        private int hitCount;
        private boolean felled;
        private long felledAtMs;
        /** Blocks the currently-displayed frame overwrote, to back it out before the next frame (the {@code //undo}). */
        private List<Schematic.PlacedBlock> currentUndo = List.of();
        /** Bumped on every frame change/reset; a scheduled fell frame aborts if it no longer matches. */
        private long animationGeneration;

        private TreeRuntime(TreePlacement placement) {
            this.placement = placement;
        }
    }
}
