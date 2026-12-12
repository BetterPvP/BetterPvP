package me.mykindos.betterpvp.core.world.zone;

import it.unimi.dsi.fastutil.longs.LongSet;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DisplayName("Composite bounds are the union of their parts")
class CompositeBoundsTest {

    private final World world = mock(World.class);

    @Test
    @DisplayName("a single part is returned as it is, and no parts is refused")
    void unwrapsOnePart() {
        final Strip only = new Strip(world, 0, 5, 1L);

        assertSame(only, CompositeBounds.of(List.of(only)));
        assertThrows(IllegalArgumentException.class, () -> CompositeBounds.of(List.of()));
    }

    @Test
    @DisplayName("it contains, and covers the columns of, what any part does")
    void union() {
        final ZoneBounds bounds = CompositeBounds.of(List.of(new Strip(world, 0, 5, 1L), new Strip(world, 20, 25, 2L)));

        assertTrue(bounds.contains(new Location(world, 3, 64, 0)));
        assertTrue(bounds.contains(new Location(world, 22, 64, 0)));
        assertFalse(bounds.contains(new Location(world, 10, 64, 0)));
        assertTrue(bounds.containsColumn(world, 25, 0, 0));
        assertFalse(bounds.containsColumn(world, 26, 0, 0));
    }

    @Test
    @DisplayName("its chunks are every part's chunks, or none when any part is ambient")
    void chunks() {
        assertEquals(Set.of(1L, 2L, 3L), CompositeBounds.of(List.of(
                new Strip(world, 0, 5, 1L, 2L), new Strip(world, 20, 25, 2L, 3L))).coveredChunks());

        assertTrue(CompositeBounds.of(List.of(new Strip(world, 0, 5, 1L), new Strip(world, 20, 25)))
                .coveredChunks().isEmpty());
    }

    @Test
    @DisplayName("its world is the first part's that has one")
    void world() {
        assertSame(world, CompositeBounds.of(List.of(new Strip(null, 0, 5), new Strip(world, 20, 25))).getWorld());
        assertNull(CompositeBounds.of(List.of(new Strip(null, 0, 5), new Strip(null, 20, 25))).getWorld());
    }

    /** A strip of x values in one world, covering the given chunk keys. */
    private static final class Strip implements ZoneBounds {

        private final @Nullable World world;
        private final int minX;
        private final int maxX;
        private final long[] chunks;

        Strip(@Nullable World world, int minX, int maxX, long... chunks) {
            this.world = world;
            this.minX = minX;
            this.maxX = maxX;
            this.chunks = chunks;
        }

        @Override
        public boolean contains(@NotNull Location location) {
            return location.getWorld() == world && location.getBlockX() >= minX && location.getBlockX() <= maxX;
        }

        @Override
        public @Nullable World getWorld() {
            return world;
        }

        @Override
        public @NotNull LongSet coveredChunks() {
            return LongSet.of(chunks);
        }
    }
}
