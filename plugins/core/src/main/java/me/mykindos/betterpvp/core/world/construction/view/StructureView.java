package me.mykindos.betterpvp.core.world.construction.view;

import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.scene.SceneObject;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import me.mykindos.betterpvp.core.sound.model.SoundDefinition;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureStatus;
import me.mykindos.betterpvp.core.world.construction.StructureStorage;
import me.mykindos.betterpvp.core.world.construction.StructureType;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.schematic.LayerPlan;
import me.mykindos.betterpvp.core.world.schematic.RenderedBuild;
import me.mykindos.betterpvp.core.world.schematic.SchematicPlacement;
import me.mykindos.betterpvp.core.world.schematic.StructureModels;
import me.mykindos.betterpvp.structure.Schematic;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * One structure as it appears in the world, kept in step with its status.
 * <p>
 * A build rises layer by layer with its job's progress and stands whole once the job is done. A structure waiting to be
 * claimed blinks with a glow and is claimed through its label. A claimed move takes the old build down and puts the new
 * one up.
 */
final class StructureView {

    /** Heard 32 blocks from the middle of the build, past the walls of the biggest ones. */
    private static final float WORK_VOLUME = 2;

    private final StructureViews views;
    private final World world;
    private final WorldContentScope scope;

    private @Nullable String shape;
    private @Nullable SchematicPlacement placement;
    private @Nullable LayerPlan plan;
    private @Nullable RenderedBuild build;
    private @Nullable StructureProp prop;
    private @Nullable ClaimFlash flash;
    /** The hoist towers around it while it is being built. */
    private @Nullable List<HoistTower> hoists;
    private int hoistedLayers;
    private @Nullable PlacedStructure structure;
    private List<StructureStorage.Slot> slots = List.of();
    private final Set<String> stocked = new HashSet<>();
    /** The models that builders placed on it. Only a finished build has them. */
    private @Nullable List<SceneObject> models;
    private boolean settled;
    private long nextWorkSound;

    StructureView(@NotNull StructureViews views, @NotNull World world, @NotNull WorldContentScope scope) {
        this.views = views;
        this.world = world;
        this.scope = scope;
    }

    void sync(@NotNull PlacedStructure structure, @NotNull StructureType type, long now) {
        this.structure = structure;
        final StructureStatus status = structure.status(now);
        if (status == StructureStatus.NOT_PLACED) {
            clear();
            return;
        }

        final String currentShape = structure.getType() + ":" + structure.getPosition();
        if (!currentShape.equals(shape)) {
            rebuild(structure, currentShape);
        }
        if (build == null || plan == null) {
            return;
        }

        show(target(structure, now));
        if (isBuilding(structure) && status != StructureStatus.READY_TO_CLAIM) {
            raiseHoists();
        } else {
            removeHoists();
        }

        if (status == StructureStatus.READY_TO_CLAIM) {
            if (flash == null) {
                flash = new ClaimFlash(world, blocks(), views.getShell());
            }
        } else if (flash != null) {
            flash.remove();
            flash = null;
        }

        if (prop != null) {
            prop.setLabel(label(type, structure, status, now));
            prop.setClaimable(status == StructureStatus.READY_TO_CLAIM);
        }
        if (build.isComplete()) {
            showModels();
        }
    }

    private void showModels() {
        if (models == null) {
            models = StructureModels.of(placement.markers()).stream().map(spawn -> {
                scope.add(spawn);
                return spawn.getObject();
            }).toList();
        }
    }

    private void hideModels() {
        if (models != null) {
            models.forEach(SceneObject::remove);
            models = null;
        }
    }

    private void raiseHoists() {
        if (hoists == null) {
            hoists = HoistSpot.around(placement).stream().map(spot -> new HoistTower(spot, scope::add)).toList();
        } else if (hoistedLayers == build.getShown()) {
            return;
        }
        hoistedLayers = build.getShown();
        final int bottom = placement.getAnchor().getBlockY() - placement.getSchematic().getAnchorY();
        int wallTop = placement.getAnchor().getBlockY();
        for (int layer = 0; layer < build.getShown(); layer++) {
            for (Schematic.PlacedBlock block : plan.layer(layer)) {
                wallTop = Math.max(wallTop, bottom + block.getY() + 1);
            }
        }
        for (HoistTower hoist : hoists) {
            hoist.raise(wallTop);
        }
    }

    private void removeHoists() {
        if (hoists != null) {
            hoists.forEach(HoistTower::remove);
            hoists = null;
        }
    }

    /** Keeps the loads of its hoist towers going up and down, once a second while the work goes on. */
    void hoistLoads(long now) {
        if (hoists != null && structure.status(now) == StructureStatus.UNDER_CONSTRUCTION) {
            hoists.forEach(HoistTower::work);
        }
    }

    void blink() {
        if (flash != null) {
            flash.blink();
        }
    }

    /** Lets whoever is near hear the work on it, every two to four seconds while it goes on. */
    void soundWork(long now) {
        if (structure == null || placement == null || now < nextWorkSound
                || structure.status(now) != StructureStatus.UNDER_CONSTRUCTION) {
            return;
        }
        nextWorkSound = now + ThreadLocalRandom.current().nextLong(2_000, 4_001);
        final BoundingBox bounds = placement.blockBounds();
        final double pitch = ThreadLocalRandom.current().nextDouble(0.92, 1.08);
        views.getSounds().playAt(bounds.getCenter().toLocation(world),
                new SoundDefinition("betterpvp:construction.work", WORK_VOLUME, (float) pitch), SoundCategory.AMBIENT);
    }

    /** Takes the structure out of the world entirely, blocks included. Its containers are written down first. */
    void clear() {
        if (build != null) {
            show(0);
        }
        release();
    }

    /** Lets go of everything shown for it except its blocks, which stay standing in the world. */
    void release() {
        save(slots);
        if (flash != null) {
            flash.remove();
        }
        if (prop != null) {
            prop.remove();
        }
        flash = null;
        prop = null;
        build = null;
        plan = null;
        placement = null;
        shape = null;
        slots = List.of();
        stocked.clear();
        hideModels();
        removeHoists();
        settled = false;
    }

    @Nullable PlacedStructure getStructure() {
        return structure;
    }

    /** Whether a world position is inside the build's bounds. */
    boolean covers(int x, int y, int z) {
        return placement != null && placement.blockBounds().contains(x + 0.5, y + 0.5, z + 0.5);
    }

    /** Writes down the container at a world position, if it is one of this structure's and is standing. */
    boolean saveAt(int x, int y, int z) {
        for (StructureStorage.Slot slot : slots) {
            if (slot.getX() == x && slot.getY() == y && slot.getZ() == z) {
                save(List.of(slot));
                return true;
            }
        }
        return false;
    }

    /**
     * Raises or lowers the build. Containers about to come down are written down and emptied first, and containers
     * that went up are filled from the record.
     */
    private void show(int layers) {
        if (build == null) {
            return;
        }
        if (layers < plan.size()) {
            hideModels();
        }
        final List<StructureStorage.Slot> lowered = new ArrayList<>();
        for (StructureStorage.Slot slot : slots) {
            if (slot.getLayer() >= layers && stocked.contains(slot.getKey())) {
                StructureStorage.close(world, slot);
                lowered.add(slot);
            }
        }
        save(lowered);
        lowered.forEach(slot -> {
            StructureStorage.empty(world, slot);
            stocked.remove(slot.getKey());
        });

        build.showUpTo(layers);

        if (structure == null) {
            return;
        }
        for (StructureStorage.Slot slot : slots) {
            if (slot.getLayer() < build.getShown() && stocked.add(slot.getKey())) {
                StructureStorage.restore(world, structure, slot);
            }
        }
        if (build.isComplete() && !settled) {
            settled = true;
            if (StructureStorage.settle(world, structure, slots)) {
                views.changed(world);
            }
        }
    }

    private void save(@NotNull List<StructureStorage.Slot> which) {
        if (structure == null) {
            return;
        }
        boolean saved = false;
        for (StructureStorage.Slot slot : which) {
            if (stocked.contains(slot.getKey())) {
                saved |= StructureStorage.capture(world, structure, slot);
            }
        }
        if (saved) {
            views.changed(world);
        }
    }

    private void rebuild(@NotNull PlacedStructure structure, @NotNull String newShape) {
        clear();
        views.getShapes().placementOf(world, structure).ifPresent(found -> {
            placement = found;
            plan = LayerPlan.of(found.getSchematic());
            build = views.getRenderer().open(found, plan, structure.getId());
            slots = StructureStorage.slots(found, plan);
            shape = newShape;

            final BoundingBox bounds = found.blockBounds();
            final Location labelAt = views.getShapes().point(world, structure, "label").orElseGet(() ->
                    new Location(world, bounds.getCenterX(), bounds.getMaxY() + 0.5, bounds.getCenterZ()));
            prop = new StructureProp(views.getPropFactory(), views.getRegistry(), labelAt,
                    player -> views.claim(player, world, structure.getId()));
            scope.add(new SceneSpawn(prop, labelAt, at -> at.getWorld().spawn(at, TextDisplay.class)));
        });
    }

    private int target(@NotNull PlacedStructure structure, long now) {
        if (!isBuilding(structure)) {
            return plan.size();
        }
        return LayerPlan.layersAt(structure.getJob().progress(now), plan.size());
    }

    private static boolean isBuilding(@NotNull PlacedStructure structure) {
        final Job job = structure.getJob();
        return job != null && job.getKind() == JobKind.BUILD;
    }

    private @NotNull List<Schematic.PlacedBlock> blocks() {
        final List<Schematic.PlacedBlock> blocks = new ArrayList<>();
        for (int layer = 0; layer < plan.size(); layer++) {
            plan.layer(layer).forEach(block -> blocks.add(placement.place(block)));
        }
        return blocks;
    }

    static @NotNull Component label(@NotNull StructureType type, @NotNull PlacedStructure structure,
                                    @NotNull StructureStatus status, long now) {
        final Component state = switch (status) {
            case UNDER_CONSTRUCTION -> timed(isBuilding(structure) ? "building" : "moving", structure, now);
            case READY_TO_CLAIM -> Translations.component("core.construction.label.ready").color(NamedTextColor.GREEN);
            case PAUSED -> timed("paused", structure, now).color(NamedTextColor.RED);
            case DISABLED -> structure.getJob() == null
                    ? Translations.component("core.construction.label.disabled").color(NamedTextColor.RED)
                    : timed("repairing", structure, now);
            case NEEDS_REPAIR -> structure.getJob() == null
                    ? Translations.component("core.construction.label.needs_repair").color(NamedTextColor.RED)
                    : timed("repairing", structure, now);
            case ACTIVE -> structure.getJob() == null ? null : timed("repairing", structure, now);
            case NOT_PLACED -> null;
        };
        if (state == null) {
            return Component.empty();
        }
        return type.getDisplayName().decorate(TextDecoration.BOLD).appendNewline().append(state);
    }

    /** A label line saying what is being done and how long is left, under {@code core.construction.label.<doing>}. */
    private static @NotNull Component timed(@NotNull String doing, @NotNull PlacedStructure structure, long now) {
        final Duration left = Duration.ofMillis(structure.getJob().remainingMillis(now));
        return Translations.component("core.construction.label." + doing,
                Component.text(UtilTime.humanReadableFormat(left), NamedTextColor.WHITE)).color(NamedTextColor.YELLOW);
    }
}
