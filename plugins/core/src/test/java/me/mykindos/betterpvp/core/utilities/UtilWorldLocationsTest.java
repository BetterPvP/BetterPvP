package me.mykindos.betterpvp.core.utilities;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Chunks and locations are written as text and read back to the same place, and the chunk nearest a player is the one
 * whose centre is closest to them.
 */
class UtilWorldLocationsTest {

    private WorldMock world;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        world = server.addSimpleWorld("plains");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aChunkIsWrittenAsTextAndReadBack() {
        final Chunk chunk = world.getChunkAt(3, -7);

        assertEquals("(3, -7)", UtilWorld.chunkToPrettyString(chunk));
        assertEquals("plains/ 3/ -7", UtilWorld.chunkToFile(chunk));
        assertEquals(chunk, UtilWorld.stringToChunk(UtilWorld.chunkToFile(chunk)));
        assertEquals(chunk, UtilWorld.stringToChunk("plains/ 3/ -7", false));
    }

    @Test
    void aChunkInAnUnknownWorldOrUnreadableTextIsNull() {
        assertNull(UtilWorld.stringToChunk("nether/ 1/ 1"));
        assertNull(UtilWorld.stringToChunk("plains/ one/ 1"));
        assertNull(UtilWorld.stringToChunk("plains"));
    }

    @Test
    void aLocationIsWrittenInFullAndReadBackWithItsFacing() {
        final Location location = new Location(world, 1.5, 64.25, -3.75, 90f, -15f);

        final String text = UtilWorld.locationToString(location, false);

        assertEquals("plains, 1.5, 64.25, -3.75, 90.0, -15.0", text);
        assertEquals(location, UtilWorld.stringToLocation(text));
    }

    @Test
    void aLocationWithoutFacingFacesStraightAhead() {
        final Location location = UtilWorld.stringToLocation("(plains, 10.0, 70.0, 20.0)");

        assertSame(world, location.getWorld());
        assertEquals(new Location(world, 10, 70, 20), location);
    }

    @Test
    void noTextIsNoLocation() {
        assertNull(UtilWorld.stringToLocation(null));
        assertNull(UtilWorld.stringToLocation(""));
    }

    @Test
    void aLocationIsShownRoundedWithOrWithoutItsWorld() {
        final Location location = new Location(world, 1.4, 64.6, -3.5);

        assertEquals("(1, 65, -3)", UtilWorld.locationToString(location));
        assertEquals("(plains, 1, 65, -3)", UtilWorld.locationToString(location, true, true));
    }

    @Test
    void theNearestChunkIsTheOneWhoseCentreIsClosest() {
        final PlayerMock player = MockBukkit.getMock().addPlayer();
        player.teleport(new Location(world, 40, 64, 40));
        final Chunk far = world.getChunkAt(10, 10);
        final Chunk near = world.getChunkAt(2, 2);
        final Chunk middle = world.getChunkAt(5, 5);

        assertSame(near, UtilWorld.closestChunkToPlayer(List.of(far, near, middle), player));
        assertSame(near, UtilWorld.closestChunkToPlayer(List.of(near, far), player));
        assertNull(UtilWorld.closestChunkToPlayer(List.of(), player));
    }

    @Test
    void mergingTakesTheOtherPlaceButKeepsTheWorldAndFacing() {
        final Location target = new Location(world, 0, 0, 0, 45f, 10f);
        final Location other = new Location(null, 5, 6, 7, 180f, 0f);

        final Location merged = UtilWorld.locMerge(target, other);

        assertSame(target, merged);
        assertEquals(new Location(world, 5, 6, 7, 45f, 10f), merged);
    }
}
