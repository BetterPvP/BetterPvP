package me.mykindos.betterpvp.core.combat.throwables.listeners;

import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * A throwable that stops at blocks lands where it strikes one, on a side face as on the top, instead of dropping
 * down the wall or bouncing off it to wherever it comes to rest.
 */
@DisplayName("Throwables stopping at blocks")
class ThrowableBlockCollisionTest {

    private static final double EPSILON = 1.0E-9;

    private WorldMock world;
    private PlayerMock thrower;
    private ThrowableListener effect;
    private ThrowableItemListener listener;
    /** What the block trace answers, and the lines it was asked about. */
    private RayTraceResult answer;
    /** Whether the answer is only in the way of a line heading east. */
    private boolean eastOnly;
    private final List<Object[]> traces = new ArrayList<>();

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        thrower = server.addPlayer();
        effect = mock(ThrowableListener.class);
        listener = new ThrowableItemListener(new ConstructorGraph(Map.of()).get(ThrowableHandler.class), (start, direction, distance) -> {
            traces.add(new Object[]{start.clone(), direction.clone(), distance});
            return eastOnly && direction.getX() <= 0.5 ? null : answer;
        });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Flying into the side of a wall stops it at the point it struck and lands it there")
    void stopsAtTheSideOfAWall() {
        final ThrowableItem throwable = throwable(true, new Vector(0.8, 0, 0));
        final Block wall = world.getBlockAt(2, 64, 0);
        wall.setType(Material.STONE);
        // It is flying east into the west face of the wall
        final Vector contact = new Vector(2.0, 64.3, 0.5);
        answer = new RayTraceResult(contact, wall, BlockFace.WEST);

        assertTrue(listener.checkBlockCollision(throwable));

        final Object[] trace = traces.getFirst();
        assertEquals(new Location(world, 1.5, 64.2 + ThrowableItemListener.ITEM_HALF_SIZE, 0.5), trace[0],
                "traced from the item's centre");
        assertEquals(new Vector(1, 0, 0), trace[1], "along its flight");
        assertEquals(0.8 + ThrowableItemListener.ITEM_HALF_SIZE, (double) trace[2], EPSILON,
                "as far as it flies this tick, plus the edge of its box");

        final Location landed = contact.toLocation(world);
        verify(effect).onThrowableHitGround(throwable, thrower, landed);
        final Item item = throwable.getItem();
        assertTrue(throwable.isStopped());
        assertEquals(new Vector(), item.getVelocity(), "it no longer moves...");
        assertFalse(item.hasGravity(), "...or drops down the wall");
        final Location rest = item.getLocation();
        assertEquals(2.0 - ThrowableItemListener.ITEM_HALF_SIZE, rest.getX(), EPSILON, "its box rests against the face");
        assertEquals(64.3 - ThrowableItemListener.ITEM_HALF_SIZE, rest.getY(), EPSILON);
        assertEquals(0.5, rest.getZ(), EPSILON);

        assertFalse(listener.checkBlockCollision(throwable), "a stopped throwable strikes only once");
        verify(effect, times(1)).onThrowableHitGround(any(), any(), any());
    }

    @Test
    @DisplayName("Already stopped against a wall by the server, it is found along the flight it was on")
    void foundBehindOnceTheServerHasMovedIt() {
        // Last check it was at x 1.5 flying east at 0.8; the server has since moved it into the wall at x 2, zeroed
        // its speed into the wall and left it starting to drop, so its velocity no longer points at the wall
        final ThrowableItem throwable = throwable(true, new Vector(0, -0.04, 0));
        throwable.setLastVelocity(new Vector(0.8, 0, 0));
        throwable.getItem().teleport(new Location(world, 2.0 - ThrowableItemListener.ITEM_HALF_SIZE, 64.2, 0.5));
        final Block wall = world.getBlockAt(2, 64, 0);
        wall.setType(Material.STONE);
        final Vector contact = new Vector(2.0, 64.3, 0.5);
        answer = new RayTraceResult(contact, wall, BlockFace.WEST);
        eastOnly = true;

        assertTrue(listener.checkBlockCollision(throwable));

        final Object[] trace = traces.getFirst();
        assertEquals(new Location(world, 1.5, 64.2 + ThrowableItemListener.ITEM_HALF_SIZE, 0.5), trace[0],
                "traced from where it was at the last check");
        assertEquals(new Vector(1, 0, 0), trace[1], "along the flight it was on");
        verify(effect).onThrowableHitGround(throwable, thrower, contact.toLocation(world));
        assertFalse(throwable.getItem().hasGravity(), "it does not drop down the wall");
    }

    @Test
    @DisplayName("Landing on top of a block rests it on the point it struck")
    void stopsOnTopOfABlock() {
        final ThrowableItem throwable = throwable(true, new Vector(0.3, -0.6, 0));
        final Block floor = world.getBlockAt(1, 63, 0);
        floor.setType(Material.STONE);
        final Vector contact = new Vector(1.7, 64.0, 0.5);
        answer = new RayTraceResult(contact, floor, BlockFace.UP);

        assertTrue(listener.checkBlockCollision(throwable));

        verify(effect).onThrowableHitGround(throwable, thrower, contact.toLocation(world));
        final Location rest = throwable.getItem().getLocation();
        assertEquals(1.7, rest.getX(), EPSILON);
        assertEquals(64.0, rest.getY(), EPSILON, "its feet on the top face");
    }

    @Test
    @DisplayName("With nothing in its way, or without opting in, it flies on")
    void fliesOnOtherwise() {
        final ThrowableItem clear = throwable(true, new Vector(0.8, 0, 0));
        answer = null;
        assertFalse(listener.checkBlockCollision(clear));
        assertFalse(clear.isStopped());
        assertTrue(clear.getItem().hasGravity());

        final ThrowableItem plain = throwable(false, new Vector(0.8, 0, 0));
        traces.clear();
        assertFalse(listener.checkBlockCollision(plain));
        assertTrue(traces.isEmpty(), "a throwable that doesn't stop at blocks never looks for them");

        final ThrowableItem resting = throwable(true, new Vector());
        assertFalse(listener.checkBlockCollision(resting));
        assertTrue(traces.isEmpty(), "nor does one that isn't moving");
        verify(effect, never()).onThrowableHitGround(any(), any(), any());
    }

    private ThrowableItem throwable(boolean stopAtBlocks, Vector velocity) {
        final Item item = world.dropItem(new Location(world, 1.5, 64.2, 0.5), new ItemStack(Material.TRIPWIRE_HOOK));
        item.setVelocity(velocity);
        final ThrowableItem throwable = new ThrowableItem(effect, item, thrower, "Hook", 10_000);
        throwable.setCollideGround(true);
        throwable.setStopAtBlocks(stopAtBlocks);
        return throwable;
    }
}
