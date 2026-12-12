package me.mykindos.betterpvp.core.world.schematic;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import me.mykindos.betterpvp.core.world.zone.ZoneBounds;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** A build fits inside an area only if every column it stands on is inside, at its bottom and at its top. */
@DisplayName("A footprint inside an area")
class FootprintWithinTest {

    private final World world = mock(World.class);

    /** Columns x 0..2 at z 0, from y 64 to 70. */
    private static Footprint row() {
        final LongSet columns = new LongOpenHashSet();
        for (int x = 0; x < 3; x++) {
            columns.add(Footprint.pack(x, 0));
        }
        return new Footprint(columns, 64, 70);
    }

    private static ZoneBounds bounds(Predicate<Location> inside) {
        return new ZoneBounds() {
            @Override
            public boolean contains(@NotNull Location location) {
                return inside.test(location);
            }

            @Override
            public @Nullable World getWorld() {
                return null;
            }

            @Override
            public @NotNull LongSet coveredChunks() {
                return new LongOpenHashSet();
            }
        };
    }

    @Test
    @DisplayName("fits when every column is inside from bottom to top")
    void fits() {
        assertTrue(row().within(bounds(at -> at.getX() < 10 && at.getY() < 80), world));
    }

    @Test
    @DisplayName("doesn't fit when one column pokes out sideways")
    void pokesOut() {
        assertFalse(row().within(bounds(at -> at.getX() < 2), world));
    }

    @Test
    @DisplayName("doesn't fit when its top rises above the area, though its bottom is inside")
    void tooTall() {
        assertFalse(row().within(bounds(at -> at.getY() < 68), world));
    }

    @Test
    @DisplayName("knows which columns it stands on")
    void columns() {
        assertTrue(row().containsColumn(2, 0));
        assertFalse(row().containsColumn(3, 0));
    }
}
