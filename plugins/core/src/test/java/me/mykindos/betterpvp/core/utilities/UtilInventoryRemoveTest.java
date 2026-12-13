package me.mykindos.betterpvp.core.utilities;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Removing a base item reads each stack through the item factory it is given, so it takes only stacks of that item.
 */
class UtilInventoryRemoveTest {

    private final BaseItem key = mock(BaseItem.class);
    private final BaseItem other = mock(BaseItem.class);
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        final ItemInstance keyInstance = mock(ItemInstance.class);
        when(keyInstance.getBaseItem()).thenReturn(key);
        final ItemInstance otherInstance = mock(ItemInstance.class);
        when(otherInstance.getBaseItem()).thenReturn(other);
        when(itemFactory.fromItemStack(any(ItemStack.class))).thenAnswer(invocation -> {
            final ItemStack stack = invocation.getArgument(0);
            return Optional.of(stack.getType() == Material.TRIPWIRE_HOOK ? keyInstance : otherInstance);
        });
        player.getInventory().setItem(0, new ItemStack(Material.TRIPWIRE_HOOK, 3));
        player.getInventory().setItem(1, new ItemStack(Material.DIRT, 10));
        player.getInventory().setItem(2, new ItemStack(Material.TRIPWIRE_HOOK, 5));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void takesTheAmountFromStacksOfThatItemOnly() {
        UtilInventory.remove(itemFactory, player, key, 6);

        assertEquals(2, count(Material.TRIPWIRE_HOOK));
        assertEquals(10, count(Material.DIRT));
    }

    @Test
    void takesNothingFromACreativePlayer() {
        player.setGameMode(GameMode.CREATIVE);

        UtilInventory.remove(itemFactory, player, key, 6);

        assertEquals(8, count(Material.TRIPWIRE_HOOK));
    }

    private int count(Material material) {
        return Arrays.stream(player.getInventory().getContents())
                .filter(stack -> stack != null && stack.getType() == material)
                .mapToInt(ItemStack::getAmount)
                .sum();
    }
}
