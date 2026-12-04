package me.mykindos.betterpvp.core.block.impl.imbuement;

import me.mykindos.betterpvp.core.imbuement.ImbuementRecipe;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("A warned socketing needs a second right-click from the same player to confirm")
class ImbuementPedestalConfirmationTest {

    private static final long WINDOW = 10_000L;

    private final ImbuementRecipeRegistry registry = mock(ImbuementRecipeRegistry.class);
    private final ImbuementPedestalData data = new ImbuementPedestalData(mock(ItemFactory.class), registry);
    private final Player player = player();
    private final Player other = player();

    ImbuementPedestalConfirmationTest() {
        when(registry.findRecipe(any())).thenReturn(Optional.of(mock(ImbuementRecipe.class)));
        data.addItem(mock(ItemInstance.class));
        data.addItem(mock(ItemInstance.class));
    }

    @Test
    @DisplayName("the first click warns, the second within the window confirms, and the one after warns again")
    void secondClickConfirms() {
        assertFalse(data.confirm(player, 0, WINDOW));
        assertTrue(data.confirm(player, WINDOW, WINDOW));
        assertFalse(data.confirm(player, WINDOW + 1, WINDOW));
    }

    @Test
    @DisplayName("a late second click, or one from another player, only warns")
    void lateOrOtherClicksOnlyWarn() {
        assertFalse(data.confirm(player, 0, WINDOW));
        assertFalse(data.confirm(player, WINDOW + 1, WINDOW));
        assertFalse(data.confirm(other, WINDOW + 2, WINDOW));
        assertFalse(data.confirm(player, WINDOW + 3, WINDOW));
    }

    @Test
    @DisplayName("changing the items on the pedestal disarms the confirmation")
    void changingItemsDisarms() {
        assertFalse(data.confirm(player, 0, WINDOW));
        data.removeLastItem();
        data.addItem(mock(ItemInstance.class));
        assertFalse(data.confirm(player, 1, WINDOW));
        assertTrue(data.confirm(player, 2, WINDOW));
    }

    private static Player player() {
        final Player player = mock(Player.class);
        final UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        return player;
    }
}
