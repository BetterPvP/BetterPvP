package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;
import me.mykindos.betterpvp.buildmod.protocol.StructureBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The sides of a structure's blocks that can be seen, worked out once, with its anchor at 0. */
final class StructureMesh {

    /** What it was made with. A resource pack that loads replaces them. */
    private final BlockStateModelSet models;
    private final List<Quad> solid = new ArrayList<>();
    private final List<Quad> translucent = new ArrayList<>();
    /** What the game draws in a way of its own, such as chests, signs and the bell between its posts. */
    private final Map<BlockPos, BlockModelRenderState> special = new LinkedHashMap<>();

    StructureMesh(StructureBlocks structure, short[] blocks, ClientLevel level) {
        final Minecraft client = Minecraft.getInstance();
        this.models = client.getModelManager().getBlockStateModelSet();
        final Space space = new Space(structure, blocks, structure.getPalette().stream().map(StructureMesh::parse).toList(), level, client.player.blockPosition());
        final ModelBlockRenderer renderer = new ModelBlockRenderer(true, true, client.getBlockColors());
        final BlockModelResolver resolver = new BlockModelResolver(client.getModelManager());
        for (int y = 0; y < structure.getHeight(); y++) {
            for (int z = 0; z < structure.getLength(); z++) {
                for (int x = 0; x < structure.getWidth(); x++) {
                    final BlockPos at = new BlockPos(x - structure.getAnchorX(), y - structure.getAnchorY(), z - structure.getAnchorZ());
                    final BlockState block = space.getBlockState(at);
                    if (block.isAir()) {
                        continue;
                    }
                    renderer.tesselateBlock(this::put, at.getX(), at.getY(), at.getZ(), space, at, block, models.get(block), block.getSeed(at));
                    if (block.hasBlockEntity()) {
                        final BlockModelRenderState state = new BlockModelRenderState();
                        resolver.update(state, block, BlockDisplayContext.create());
                        // Its ordinary sides, such as the posts of a bell, are drawn already
                        state.setupModel(new Matrix4f(), false);
                        special.put(at, state);
                    }
                }
            }
        }
    }

    /** Air for a block that this version of the game doesn't know. */
    private static BlockState parse(@Nullable String block) {
        try {
            return block == null ? Blocks.AIR.defaultBlockState() : BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, block, false).blockState();
        } catch (CommandSyntaxException unknown) {
            return Blocks.AIR.defaultBlockState();
        }
    }

    private void put(float x, float y, float z, BakedQuad quad, QuadInstance look) {
        (quad.materialInfo().layer().translucent() ? translucent : solid).add(new Quad(x, y, z, quad, new int[]{look.getColor(0), look.getColor(1), look.getColor(2), look.getColor(3)}));
    }

    boolean isOutdated() {
        return models != Minecraft.getInstance().getModelManager().getBlockStateModelSet();
    }

    /** Draws it at the corner of the block that the pose is at. It is as bright by night, so that it can always be seen. */
    void submit(PoseStack pose, SubmitNodeCollector collector) {
        if (!solid.isEmpty()) {
            collector.submitCustomGeometry(pose, RenderTypes.cutoutMovingBlock(), (at, vertices) -> draw(solid, at, vertices));
        }
        if (!translucent.isEmpty()) {
            collector.submitCustomGeometry(pose, RenderTypes.translucentMovingBlock(), (at, vertices) -> draw(translucent, at, vertices));
        }
        special.forEach((at, state) -> {
            pose.pushPose();
            pose.translate(at.getX(), at.getY(), at.getZ());
            state.submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        });
    }

    private static void draw(List<Quad> quads, PoseStack.Pose pose, VertexConsumer vertices) {
        final Vector3f vertex = new Vector3f();
        for (Quad quad : quads) {
            final Vector3fc normal = quad.quad.direction().getUnitVec3f();
            for (int corner = 0; corner < BakedQuad.VERTEX_COUNT; corner++) {
                final Vector3fc from = quad.quad.position(corner);
                pose.pose().transformPosition(quad.x + from.x(), quad.y + from.y(), quad.z + from.z(), vertex);
                final long texture = quad.quad.packedUV(corner);
                vertices.addVertex(vertex.x, vertex.y, vertex.z, quad.colors[corner], UVPair.unpackU(texture), UVPair.unpackV(texture),
                        OverlayTexture.NO_OVERLAY, LightCoordsUtil.FULL_BRIGHT, normal.x(), normal.y(), normal.z());
            }
        }
    }

    @Value
    private static class Quad {

        float x;
        float y;
        float z;
        BakedQuad quad;
        /** Of each corner, with its shadow in it. */
        int[] colors;
    }

    /** The structure as a world of its own. */
    @Value
    private static class Space implements BlockAndTintGetter {

        StructureBlocks structure;
        short[] blocks;
        List<BlockState> palette;
        ClientLevel level;
        /** Where the colors of grass, leaves and water are taken from. */
        BlockPos colors;

        @Override
        public BlockState getBlockState(BlockPos at) {
            final int x = at.getX() + structure.getAnchorX();
            final int y = at.getY() + structure.getAnchorY();
            final int z = at.getZ() + structure.getAnchorZ();
            if (x < 0 || y < 0 || z < 0 || x >= structure.getWidth() || y >= structure.getHeight() || z >= structure.getLength()) {
                return Blocks.AIR.defaultBlockState();
            }
            final int place = Short.toUnsignedInt(blocks[x + structure.getWidth() * (z + structure.getLength() * y)]);
            return place == 0 || place > palette.size() ? Blocks.AIR.defaultBlockState() : palette.get(place - 1);
        }

        @Override
        public FluidState getFluidState(BlockPos at) {
            return getBlockState(at).getFluidState();
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos at) {
            return null;
        }

        @Override
        public CardinalLighting cardinalLighting() {
            return level.cardinalLighting();
        }

        @Override
        public int getBlockTint(BlockPos at, ColorResolver resolver) {
            return level.getBlockTint(colors, resolver);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return LevelLightEngine.EMPTY;
        }

        @Override
        public int getHeight() {
            return structure.getHeight();
        }

        @Override
        public int getMinY() {
            return -structure.getAnchorY();
        }
    }
}
