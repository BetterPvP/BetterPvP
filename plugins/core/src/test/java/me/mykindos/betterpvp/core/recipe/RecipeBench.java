package me.mykindos.betterpvp.core.recipe;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * An item factory and the stacks it knows, for recipe tests that run without a server. A stack's amount can be
 * changed with {@code setAmount}, and the factory reads it back as an instance of the same base item.
 */
public final class RecipeBench {

    private final ItemFactory factory = mock(ItemFactory.class);

    public RecipeBench() {
        when(factory.fromItemStack(any())).thenReturn(Optional.empty());
        when(factory.fromArray(any())).thenAnswer(invocation -> {
            final List<ItemInstance> instances = new ArrayList<>();
            for (ItemStack stack : (ItemStack[]) invocation.getArgument(0)) {
                instances.add(stack == null ? null : factory.fromItemStack(stack).orElse(null));
            }
            return instances;
        });
    }

    public ItemFactory factory() {
        return factory;
    }

    /** A stack of {@code amount} that the factory reads as {@code item}. */
    public ItemStack stack(BaseItem item, int amount) {
        final ItemStack stack = mock(ItemStack.class);
        final int[] current = {amount};
        when(stack.getType()).thenReturn(Material.STONE);
        when(stack.getAmount()).thenAnswer(invocation -> current[0]);
        doAnswer(invocation -> current[0] = invocation.getArgument(0)).when(stack).setAmount(anyInt());
        when(stack.clone()).thenAnswer(invocation -> stack(item, current[0]));
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getBaseItem()).thenReturn(item);
        when(instance.createItemStack()).thenReturn(stack);
        when(instance.getItemStack()).thenReturn(stack);
        when(factory.fromItemStack(stack)).thenReturn(Optional.of(instance));
        return stack;
    }

    /** The instance the factory reads from {@code stack}. */
    public ItemInstance instance(ItemStack stack) {
        return factory.fromItemStack(stack).orElseThrow();
    }

    /** A stack the factory doesn't know, such as a vanilla item. */
    public static ItemStack unknown() {
        final ItemStack stack = mock(ItemStack.class);
        when(stack.getType()).thenReturn(Material.STONE);
        when(stack.getAmount()).thenReturn(1);
        return stack;
    }

    public static ItemStack air() {
        final ItemStack stack = mock(ItemStack.class);
        when(stack.getType()).thenReturn(Material.AIR);
        return stack;
    }

    @SafeVarargs
    public static <T> Map<Integer, T> slots(T... contents) {
        final Map<Integer, T> slots = new HashMap<>();
        for (int i = 0; i < contents.length; i++) {
            slots.put(i, contents[i]);
        }
        return slots;
    }
}
