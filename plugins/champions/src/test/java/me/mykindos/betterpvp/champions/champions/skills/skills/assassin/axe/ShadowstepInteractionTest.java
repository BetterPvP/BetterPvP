package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/**
 * Where Shadowstep (CLANS-220) lands: behind the target, facing them, on their level.
 */
@DisplayName("Shadowstep lands behind its target")
class ShadowstepInteractionTest {

    private final World world = mock(World.class);

    @Test
    @DisplayName("behind a target facing south, on the north side, facing south")
    void behindFacingSouth() {
        final Location target = new Location(world, 10, 64, 10, 0, 0); // yaw 0 faces +z
        final Location spot = ShadowstepInteraction.behind(target, 1.2);
        assertEquals(10, spot.getX(), 1.0E-9);
        assertEquals(64, spot.getY(), 1.0E-9);
        assertEquals(8.8, spot.getZ(), 1.0E-9);
        assertEquals(0, spot.getYaw(), 1.0E-3);
        assertEquals(0, spot.getPitch(), 1.0E-3);
    }

    @Test
    @DisplayName("a target looking up or down still has a behind: their pitch is ignored")
    void ignoresPitch() {
        final Location target = new Location(world, 0, 64, 0, 90, -60); // yaw 90 faces -x
        final Location spot = ShadowstepInteraction.behind(target, 2);
        assertEquals(2, spot.getX(), 1.0E-9);
        assertEquals(64, spot.getY(), 1.0E-9);
        assertEquals(0, spot.getZ(), 1.0E-9);
        assertEquals(90, spot.getYaw(), 1.0E-3);
    }
}
