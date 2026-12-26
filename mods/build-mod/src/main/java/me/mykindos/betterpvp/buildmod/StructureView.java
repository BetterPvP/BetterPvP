package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.FindStructureBlocks;
import me.mykindos.betterpvp.buildmod.protocol.StructureBlocks;
import me.mykindos.betterpvp.datapoint.DatapointType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The structures that the game places at datapoints, where they will stand. They are only drawn, and never in the world. */
final class StructureView {

    /** The milliseconds before it asks again. The server says nothing as long as it has none. */
    private static final long PATIENCE = 60_000;

    /** Each that was asked for, by its name. */
    private final Map<String, Shown> structures = new HashMap<>();

    void clear() {
        structures.clear();
    }

    void show(StructureBlocks sent) {
        final Shown shown = structures.get(sent.getStructure());
        // Any server can send one, and a broken one would crash the game
        if (shown != null && Float.isFinite(sent.getYaw())) {
            sent.unpack().ifPresent(blocks -> {
                shown.sent = sent;
                shown.blocks = blocks;
                shown.mesh = null;
            });
        }
    }

    /** Draws what the game places at a datapoint, once the server sent it. */
    void draw(LevelRenderContext context, ClientLevel level, DatapointType type, Datapoint datapoint) {
        final String structure = type.structureOf(datapoint.getProperties()).orElse(null);
        if (structure == null) {
            return;
        }
        final Shown shown = structures.computeIfAbsent(structure, name -> new Shown());
        if (shown.sent == null) {
            final long now = Util.getMillis();
            if (shown.asked == null || now - shown.asked > PATIENCE) {
                shown.asked = now;
                ClientPlayNetworking.send(BuildPayload.of(new FindStructureBlocks(structure)));
            }
            return;
        }
        final Datapoint.Position position = datapoint.getPositions().getFirst();
        final BlockPos at = BlockPos.containing(position.getX(), position.getY(), position.getZ());
        final CameraRenderState camera = context.levelState().cameraRenderState;
        if (!camera.cullFrustum.isVisible(shown.around(at))) {
            return;
        }
        if (shown.mesh == null || shown.mesh.isOutdated()) {
            shown.mesh = new StructureMesh(shown.sent, shown.blocks, level);
        }
        final Vec3 eye = camera.pos;
        final PoseStack pose = context.poseStack();
        pose.pushPose();
        pose.translate(at.getX() + 0.5 - eye.x, at.getY() - eye.y, at.getZ() + 0.5 - eye.z);
        pose.rotate(Axis.YP.rotationDegrees(90 * (type.isUnturned() ? 0 : turns(shown.sent.getYaw(), datapoint.getYaw()))));
        pose.translate(-0.5, 0, -0.5);
        shown.mesh.submit(pose, context.submitNodeCollector());
        pose.popPose();
    }

    /** The quarter turns that the game gives it, which are counter-clockwise from above. Blocks have no other angles. */
    private static int turns(float from, float to) {
        return -Math.round((to - from) / 90);
    }

    private static final class Shown {

        /** When the server was last asked. */
        private @Nullable Long asked;
        /** Null until the server sent it. */
        private @Nullable StructureBlocks sent;
        private short[] blocks;
        private @Nullable StructureMesh mesh;

        /** A space that it fits in, whichever way it is turned. */
        private AABB around(BlockPos at) {
            final int side = Math.max(sent.getWidth(), sent.getLength()) + Math.max(Math.abs(sent.getAnchorX()), Math.abs(sent.getAnchorZ()));
            return new AABB(at).inflate(side, 0, side).expandTowards(0, sent.getHeight(), 0).expandTowards(0, -sent.getAnchorY(), 0);
        }
    }
}
