package me.mykindos.betterpvp.structure;

import org.bukkit.Axis;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.Orientable;
import org.bukkit.block.data.Rotatable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A block's own facing turns with the structure, on a copy, the same way {@link BlockTransform#rotateBlock} turns positions. */
@DisplayName("Rotating block data")
class BlockDataRotationTest {

    @Test
    @DisplayName("no turn hands back the same data, uncopied")
    void noTurnIsTheSameData() {
        final BlockData data = mock(BlockData.class);

        assertSame(data, BlockTransform.rotateData(data, 4));
        verify(data, never()).clone();
    }

    @Test
    @DisplayName("a log lying along X lies along Z after a quarter turn, and an upright log stays upright")
    void logsSwapHorizontalAxes() {
        assertEquals(Axis.Z, axisAfter(Axis.X, 1));
        assertEquals(Axis.X, axisAfter(Axis.Z, 1));
        assertEquals(Axis.X, axisAfter(Axis.X, 2));
        assertEquals(Axis.Y, axisAfter(Axis.Y, 1));
    }

    @Test
    @DisplayName("a sign turns north to west, west to south, and its diagonals with it")
    void signsTurnWithTheStructure() {
        assertEquals(BlockFace.WEST, rotationAfter(BlockFace.NORTH, 1));
        assertEquals(BlockFace.SOUTH, rotationAfter(BlockFace.NORTH, 2));
        assertEquals(BlockFace.EAST, rotationAfter(BlockFace.NORTH, -1));
        assertEquals(BlockFace.NORTH_WEST, rotationAfter(BlockFace.NORTH_EAST, 1));
        assertEquals(BlockFace.SOUTH_EAST, rotationAfter(BlockFace.NORTH_WEST, 2));
        assertEquals(BlockFace.NORTH_NORTH_EAST, rotationAfter(BlockFace.NORTH_NORTH_EAST, 1),
                "sixteenth turns are left as they are");
    }

    @Test
    @DisplayName("a directional block turns only to a facing it allows, and up and down never turn")
    void directionalBlocksKeepToTheirFaces() {
        final Set<BlockFace> horizontal = Set.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST);
        assertEquals(BlockFace.WEST, facingAfter(BlockFace.NORTH, horizontal, 1));
        assertEquals(BlockFace.NORTH, facingAfter(BlockFace.EAST, horizontal, 1));
        assertEquals(BlockFace.UP, facingAfter(BlockFace.UP, Set.of(BlockFace.UP, BlockFace.DOWN), 1));
        assertEquals(BlockFace.NORTH, facingAfter(BlockFace.NORTH, Set.of(BlockFace.NORTH, BlockFace.SOUTH), 1),
                "a facing the block cannot take is left alone");
    }

    @Test
    @DisplayName("a fence's connections turn with it")
    void fencesTurnTheirConnections() {
        final Map<BlockFace, Boolean> faces = new EnumMap<>(BlockFace.class);
        faces.put(BlockFace.NORTH, true);
        faces.put(BlockFace.EAST, true);
        faces.put(BlockFace.SOUTH, false);
        faces.put(BlockFace.WEST, false);
        final MultipleFacing fence = mock(MultipleFacing.class);
        when(fence.clone()).thenReturn(fence);
        when(fence.getAllowedFaces()).thenReturn(faces.keySet());
        when(fence.hasFace(any())).thenAnswer(call -> faces.get(call.<BlockFace>getArgument(0)));
        doAnswer(call -> faces.put(call.getArgument(0), call.getArgument(1))).when(fence).setFace(any(), anyBoolean());

        BlockTransform.rotateData(fence, 1);

        assertTrue(faces.get(BlockFace.NORTH), "east turned to north");
        assertTrue(faces.get(BlockFace.WEST), "north turned to west");
        assertFalse(faces.get(BlockFace.EAST));
        assertFalse(faces.get(BlockFace.SOUTH));
    }

    @Test
    @DisplayName("a block with no facing is copied and otherwise unchanged")
    void aBlockWithoutAFacingIsCopied() {
        final BlockData stone = mock(BlockData.class);
        final BlockData copy = mock(BlockData.class);
        when(stone.clone()).thenReturn(copy);

        assertSame(copy, BlockTransform.rotateData(stone, 1));
    }

    private static Axis axisAfter(Axis start, int turns) {
        final AtomicReference<Axis> axis = new AtomicReference<>(start);
        final Orientable log = mock(Orientable.class);
        when(log.clone()).thenReturn(log);
        when(log.getAxis()).thenAnswer(call -> axis.get());
        doAnswer(call -> {
            axis.set(call.getArgument(0));
            return null;
        }).when(log).setAxis(any());
        BlockTransform.rotateData(log, turns);
        return axis.get();
    }

    private static BlockFace rotationAfter(BlockFace start, int turns) {
        final AtomicReference<BlockFace> rotation = new AtomicReference<>(start);
        final Rotatable sign = mock(Rotatable.class);
        when(sign.clone()).thenReturn(sign);
        when(sign.getRotation()).thenAnswer(call -> rotation.get());
        doAnswer(call -> {
            rotation.set(call.getArgument(0));
            return null;
        }).when(sign).setRotation(any());
        BlockTransform.rotateData(sign, turns);
        return rotation.get();
    }

    private static BlockFace facingAfter(BlockFace start, Set<BlockFace> allowed, int turns) {
        final AtomicReference<BlockFace> facing = new AtomicReference<>(start);
        final Directional block = mock(Directional.class);
        when(block.clone()).thenReturn(block);
        when(block.getFaces()).thenReturn(allowed);
        when(block.getFacing()).thenAnswer(call -> facing.get());
        doAnswer(call -> {
            facing.set(call.getArgument(0));
            return null;
        }).when(block).setFacing(any());
        BlockTransform.rotateData(block, turns);
        return facing.get();
    }
}
