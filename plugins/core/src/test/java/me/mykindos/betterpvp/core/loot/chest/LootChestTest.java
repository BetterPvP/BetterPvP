package me.mykindos.betterpvp.core.loot.chest;

import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.loot.LootBundle;
import me.mykindos.betterpvp.core.loot.LootContext;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Where a loot chest stands")
class LootChestTest {

    private final World world = mock(World.class);
    private final LootChestManager chests = mock(LootChestManager.class);
    private final LootBundle bundle = mock(LootBundle.class);

    @Test
    @DisplayName("on the ground below its place")
    void onGround() {
        when(world.rayTraceBlocks(any(Location.class), eq(new Vector(0, -1, 0)), anyDouble(), any(FluidCollisionMode.class), eq(true)))
                .thenReturn(new RayTraceResult(new Vector(3.5, 64, 7.5)));

        assertEquals(64, place(66).getY());
    }

    @Test
    @DisplayName("where it was put when there is no ground")
    void aboveNothing() {
        assertEquals(67, place(66).getY());
    }

    private Location place(double height) {
        final LootContext context = mock(LootContext.class);
        when(bundle.getContext()).thenReturn(context);
        when(context.getLocation()).thenReturn(new Location(world, 3.5, height, 7.5));
        when(chests.place(eq("captain_chest"), any())).thenReturn(mock(ShownModel.class));

        new LootChest(() -> chests, "captain_chest", mock(SoundEffect.class), 0, 0).award(bundle);

        final ArgumentCaptor<Location> at = ArgumentCaptor.forClass(Location.class);
        verify(chests).place(eq("captain_chest"), at.capture());
        return at.getValue();
    }
}
