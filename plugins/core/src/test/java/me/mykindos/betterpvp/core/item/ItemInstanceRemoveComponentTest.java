package me.mykindos.betterpvp.core.item;

import lombok.Value;
import me.mykindos.betterpvp.core.item.component.ItemComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.serialization.StatSerializationRegistry;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentDeserializer;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializer;
import me.mykindos.betterpvp.core.item.component.serialization.impl.StatContainerSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Removing a component from an item")
class ItemInstanceRemoveComponentTest {

    private static final NamespacedKey TAG = new NamespacedKey("test", "tag");

    private final FakeItemData data = new FakeItemData();

    @Test
    @DisplayName("returns an instance without it and leaves the original alone")
    void returnsAnInstanceWithoutItAndLeavesTheOriginalAlone() {
        final ComponentSerializationRegistry registry = new ComponentSerializationRegistry();
        registry.register(new TagSerializer());
        final BaseItem baseItem = mock(BaseItem.class);
        when(baseItem.shouldSerializeComponent(any())).thenReturn(true);
        final ItemInstance original = new ItemInstance(baseItem, data.stack(), registry)
                .withComponent(new Tag("kept"));

        final ItemInstance removed = original.removeComponent(new Tag("kept"));

        assertTrue(removed.getComponent(Tag.class).isEmpty(), "The result still has the component");
        assertTrue(new ItemInstance(baseItem, original.getItemStack(), registry).getComponent(Tag.class).isPresent(),
                "The original item's stack lost the component");
    }

    @Test
    @DisplayName("deleting stats removes them from the item")
    void deletingStatsRemovesThemFromTheItem() {
        final PersistentDataContainer container = data.container();
        final StatContainerSerializer serializer = new StatContainerSerializer(mock(StatSerializationRegistry.class));
        serializer.serialize(new StatContainerComponent(), container);
        assertTrue(container.has(serializer.getKey()));

        serializer.delete(new StatContainerComponent(), container);

        assertFalse(container.has(serializer.getKey()));
    }

    @Value
    private static class Tag implements ItemComponent {

        String value;

        @Override
        public @NotNull NamespacedKey getNamespacedKey() {
            return TAG;
        }

        @Override
        public ItemComponent copy() {
            return this;
        }

    }

    private static final class TagSerializer implements ComponentSerializer<Tag>, ComponentDeserializer<Tag> {

        @Override
        public @NotNull NamespacedKey getKey() {
            return TAG;
        }

        @Override
        public @NotNull Class<Tag> getType() {
            return Tag.class;
        }

        @Override
        public void serialize(Tag instance, @NotNull PersistentDataContainer container) {
            container.set(TAG, PersistentDataType.STRING, instance.getValue());
        }

        @Override
        public void delete(Tag instance, @NotNull PersistentDataContainer container) {
            container.remove(TAG);
        }

        @Override
        public Tag deserialize(@NotNull ItemInstance item, @NotNull PersistentDataContainer container) {
            return new Tag(container.get(TAG, PersistentDataType.STRING));
        }

    }

}
