package me.mykindos.betterpvp.core.block.impl.imbuement;

import me.mykindos.betterpvp.core.imbuement.StandardImbuementRecipe;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Imbuing gathers the items, expands, and either crafts or fails")
class ImbuementPedestalRecipeExecutorTest {

    private ServerMock server;
    private WorldMock world;
    private Location pedestal;
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ImbuementPedestalDisplayManager display = mock(ImbuementPedestalDisplayManager.class);
    private ImbuementPedestalRecipeExecutor executor;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("altar");
        pedestal = new Location(world, 0, 64, 0);
        when(display.getPedestalLocation()).thenReturn(pedestal);
        executor = new ImbuementPedestalRecipeExecutor(itemFactory, display);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("starting hides the ready display, and a second start or a pedestal with no place is refused")
    void startingIsGuarded() {
        final Player player = server.addPlayer();
        assertFalse(executor.updateRecipeExecution());

        assertTrue(executor.executeRecipe(mock(StandardImbuementRecipe.class), player));
        verify(display).hideRecipeReadyDisplay();
        assertTrue(executor.isExecutingRecipe());
        assertThrows(IllegalStateException.class,
                () -> executor.executeRecipe(mock(StandardImbuementRecipe.class), player));

        final ImbuementPedestalDisplayManager nowhere = mock(ImbuementPedestalDisplayManager.class);
        assertThrows(IllegalStateException.class, () -> new ImbuementPedestalRecipeExecutor(itemFactory, nowhere)
                .executeRecipe(mock(StandardImbuementRecipe.class), player));
    }

    @Test
    @DisplayName("the items gather first, then the expansion runs its two seconds before finishing")
    void gatheringThenExpansion() {
        executor.executeRecipe(mock(StandardImbuementRecipe.class), server.addPlayer());

        when(display.moveItemsToCenter(anyLong())).thenReturn(false);
        assertFalse(executor.updateRecipeExecution());
        assertEquals(0, executor.getRecipePhase());

        when(display.moveItemsToCenter(anyLong())).thenReturn(true);
        assertFalse(executor.updateRecipeExecution());
        assertEquals(1, executor.getRecipePhase());

        assertFalse(executor.updateRecipeExecution());
        verify(display).updateExpansionPhase(anyLong());
        assertEquals(1, executor.getRecipePhase());
    }

    @Test
    @DisplayName("about one expansion in five fails, and a failure breaks the items apart half a second later")
    void aboutOneInFiveFails() {
        int failures = 0;
        for (int i = 0; i < 1_000; i++) {
            executor.reset();
            executor.setExecutingRecipe(true);
            executor.setRecipePhase(1);
            executor.setRecipeStartTime(System.currentTimeMillis() - 5_000);
            final boolean done = executor.updateRecipeExecution();
            if (!done) {
                assertEquals(2, executor.getRecipePhase());
                failures++;
            }
        }
        assertTrue(failures > 120 && failures < 280, failures + " failures in 1000");

        executor.setExecutingRecipe(true);
        executor.setRecipePhase(2);
        executor.setRecipeStartTime(System.currentTimeMillis());
        assertFalse(executor.updateRecipeExecution());
        executor.setRecipeStartTime(System.currentTimeMillis() - 1_000);
        assertTrue(executor.updateRecipeExecution());
        assertFalse(executor.isExecutingRecipe());
        verify(display).clearAllFlyingItems();
    }
}
