package me.mykindos.betterpvp.core.recipe;

import me.mykindos.betterpvp.core.access.AccessScope;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.BaseItem;
import net.kyori.adventure.key.Key;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecipeAccessTest {

    private static final NamespacedKey KEY = new NamespacedKey("core", "steel_sword");

    private final ItemAccessService service = mock(ItemAccessService.class);
    private final BaseItem result = mock(BaseItem.class);
    private final Player player = mock(Player.class);

    @Test
    void aBoundRecipeAsksTheAccessServiceUnderItsKey() {
        final RecipeAccess access = new RecipeAccess();
        access.bind(KEY, service);
        when(service.isAllowed(player, result, Key.key("core", "steel_sword"), AccessScope.CRAFT)).thenReturn(false);

        assertFalse(access.allows(player, result));
        assertEquals(KEY, access.key());
    }

    @Test
    void bindingTwiceFailsAndNamesBothKeys() {
        final RecipeAccess access = new RecipeAccess();
        access.bind(KEY, service);

        final IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> access.bind(new NamespacedKey("core", "other"), service));
        assertTrue(e.getMessage().contains("core:steel_sword"), e.getMessage());
        assertTrue(e.getMessage().contains("core:other"), e.getMessage());
        assertEquals(KEY, access.key());
    }

    @Test
    void anUnregisteredRecipeFailsWhenAPlayerCrafts() {
        final RecipeAccess access = new RecipeAccess();

        final IllegalStateException e = assertThrows(IllegalStateException.class, () -> access.allows(player, result));
        assertTrue(e.getMessage().contains("before it was registered"), e.getMessage());
        verifyNoInteractions(service);
    }

    @Test
    void noPlayerIsAlwaysAllowedAndAsksNoOne() {
        final RecipeAccess access = new RecipeAccess();
        access.bind(KEY, service);
        when(service.isAllowed(any(), any(), any(), any())).thenReturn(false);

        assertTrue(access.allows(null, result));
    }
}
