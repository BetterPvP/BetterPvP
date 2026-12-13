package me.mykindos.betterpvp.core.item;

import lombok.Value;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataAdapterContext;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Item stacks and persistent data containers backed by maps, for item tests that run without a server. A container
 * remembers each value's type, and a cloned stack gets its own copy of the data.
 */
public final class FakeItemData {

    private final Map<PersistentDataContainer, Map<NamespacedKey, Stored>> contents = new IdentityHashMap<>();

    public ItemStack stack() {
        return stack(container());
    }

    public PersistentDataContainer container() {
        return container(new HashMap<>());
    }

    private ItemStack stack(PersistentDataContainer root) {
        final ItemMeta meta = mock(ItemMeta.class);
        when(meta.getPersistentDataContainer()).thenReturn(root);
        final ItemStack stack = mock(ItemStack.class);
        when(stack.getItemMeta()).thenReturn(meta);
        when(stack.clone()).thenAnswer(invocation -> stack(copy(root)));
        return stack;
    }

    private PersistentDataContainer copy(PersistentDataContainer container) {
        final Map<NamespacedKey, Stored> copied = new HashMap<>();
        contents.get(container).forEach((key, stored) -> copied.put(key,
                stored.getValue() instanceof PersistentDataContainer nested
                        ? new Stored(stored.getType(), copy(nested)) : stored));
        return container(copied);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private PersistentDataContainer container(Map<NamespacedKey, Stored> data) {
        final PersistentDataContainer container = mock(PersistentDataContainer.class);
        contents.put(container, data);
        final PersistentDataAdapterContext context = mock(PersistentDataAdapterContext.class);
        when(context.newPersistentDataContainer()).thenAnswer(invocation -> container());
        when(container.getAdapterContext()).thenReturn(context);
        when(container.has(any(NamespacedKey.class)))
                .thenAnswer(invocation -> data.containsKey(invocation.getArgument(0)));
        when(container.has(any(NamespacedKey.class), any(PersistentDataType.class))).thenAnswer(invocation -> {
            final Stored stored = data.get(invocation.getArgument(0));
            return stored != null && stored.getType() == invocation.getArgument(1);
        });
        when(container.get(any(NamespacedKey.class), any(PersistentDataType.class))).thenAnswer(invocation -> {
            final Stored stored = data.get(invocation.getArgument(0));
            return stored == null ? null : stored.getValue();
        });
        when(container.getOrDefault(any(NamespacedKey.class), any(PersistentDataType.class), any()))
                .thenAnswer(invocation -> {
                    final Stored stored = data.get(invocation.getArgument(0));
                    return stored == null ? invocation.getArgument(2) : stored.getValue();
                });
        doAnswer(invocation -> data.put(invocation.getArgument(0),
                new Stored(invocation.getArgument(1), invocation.getArgument(2))))
                .when(container).set(any(NamespacedKey.class), any(PersistentDataType.class), any());
        doAnswer(invocation -> data.remove(invocation.getArgument(0))).when(container).remove(any(NamespacedKey.class));
        when(container.isEmpty()).thenAnswer(invocation -> data.isEmpty());
        return container;
    }

    @Value
    private static class Stored {
        Object type;
        Object value;
    }

}
