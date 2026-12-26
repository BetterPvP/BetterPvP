package me.mykindos.betterpvp.buildmod;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.ResizePlot;
import me.mykindos.betterpvp.buildmod.protocol.Structures;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The structures of the world the player is in. Shows the name of each over its plot, and the box of the plot the player is at. */
final class PlotView {

    /** Clicking a structure takes the player this close. */
    private static final double NEAR = 5;
    private static final float NAME_SCALE = 1.6F;
    private static final int SIDE_FILL = 0x66E8963C;

    private @Nullable Structures structures;
    /** The world they are in. The player can have left it since. */
    private @Nullable ClientLevel level;
    /** The structure whose plot gets another size. Its box shows then, wherever the player is. */
    @Nullable String resizing;
    /** The side that is about to move. */
    ResizePlot.@Nullable Side marked;

    void show(Minecraft client, Structures structures) {
        this.structures = structures;
        this.level = client.level;
    }

    void clear() {
        structures = null;
        level = null;
    }

    boolean isIn(Minecraft client) {
        return structures != null && client.level == level;
    }

    Structures get() {
        return structures;
    }

    Optional<Structures.Structure> find(String id) {
        return structures.getStructures().stream().filter(structure -> structure.getId().equals(id)).findAny();
    }

    /** The plot the player is on or right beside. */
    Optional<Structures.Structure> here(Minecraft client) {
        final Vec3 player = client.player.position();
        return structures.getStructures().stream().filter(structure -> distance(structure, player) <= NEAR)
                .min((one, other) -> Double.compare(distance(one, player), distance(other, player)));
    }

    /** From above, since builders fly. */
    private static double distance(Structures.Structure structure, Vec3 player) {
        final double x = Math.max(0, Math.max(structure.getMinX() - player.x, player.x - structure.getMaxX() - 1));
        final double z = Math.max(0, Math.max(structure.getMinZ() - player.z, player.z - structure.getMaxZ() - 1));
        return Math.sqrt(x * x + z * z);
    }

    /** What is drawn in a tick shows until the next one. */
    void tick(Minecraft client) {
        if (!isIn(client)) {
            return;
        }
        (resizing == null ? here(client) : find(resizing)).ifPresent(structure -> {
            final AABB box = boxOf(structure);
            WorldMarks.box(box, PanelScreen.ORANGE, false);
            if (marked != null && !WorldMarks.hidden) {
                Gizmos.rect(box.getMinPosition(), box.getMaxPosition(), Direction.valueOf(marked.name()), GizmoStyle.fill(SIDE_FILL));
            }
        });
    }

    void drawNames(LevelRenderContext context) {
        final Minecraft client = Minecraft.getInstance();
        if (isIn(client) && !client.gui.hud.isHidden()) {
            WorldMarks.labels(context, structures.getStructures().stream().map(structure -> new WorldMarks.Label(structure.getName(),
                    new Vec3((structure.getMinX() + structure.getMaxX() + 1) / 2.0, structure.getMaxY() + 2.5, (structure.getMinZ() + structure.getMaxZ() + 1) / 2.0),
                    colorOf(structure), NAME_SCALE)).toList());
        }
    }

    private static AABB boxOf(Structures.Structure structure) {
        return new AABB(structure.getMinX(), structure.getMinY(), structure.getMinZ(), structure.getMaxX() + 1, structure.getMaxY() + 1, structure.getMaxZ() + 1);
    }

    /** White when there is nothing to do, or the server hasn't looked yet. */
    private static int colorOf(Structures.Structure structure) {
        return isProblem(structure) ? PanelScreen.ORANGE : isToPublish(structure) ? PanelScreen.GREEN : PanelScreen.WHITE;
    }

    static boolean isProblem(Structures.Structure structure) {
        return Structures.Structure.NO_ANCHOR.equals(structure.getState()) || Structures.Structure.NO_MODEL.equals(structure.getState());
    }

    static boolean isToPublish(Structures.Structure structure) {
        return Structures.Structure.CHANGED.equals(structure.getState()) || Structures.Structure.NEW.equals(structure.getState());
    }

    /** Any server can send structures, and a broken one would crash the game. */
    static boolean isUsable(Structures structures) {
        return structures.getBuild() != null && isFull(structures.getGroups()) && isFull(structures.getStructures())
                && structures.getStructures().stream().flatMap(structure -> Stream.of(structure.getId() != null, structure.getName() != null, structure.getRow() != null,
                        structure.getMissingModel() == null || structure.getMissingModel().getName() != null))
                .allMatch(there -> there);
    }

    private static boolean isFull(@Nullable List<?> list) {
        return list != null && list.stream().allMatch(item -> item != null);
    }
}
