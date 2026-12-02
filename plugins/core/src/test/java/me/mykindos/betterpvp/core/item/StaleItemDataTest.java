package me.mykindos.betterpvp.core.item;

import lombok.Value;
import me.mykindos.betterpvp.core.item.component.ItemComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.serialization.RuneContainerSerializer;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.serialization.StatDeserializer;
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

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("An item whose saved data the server no longer knows")
class StaleItemDataTest {

    private static final NamespacedKey TAG = new NamespacedKey("test", "tag");
    private static final NamespacedKey GONE_RUNE = new NamespacedKey("test", "gone");

    private final FakeItemData data = new FakeItemData();

    @Test
    @DisplayName("loads its stats without one that can no longer be read")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void loadsItsStatsWithoutOneThatCanNoLongerBeRead() {
        final StatDeserializer stale = mock(StatDeserializer.class);
        when(stale.hasData(any())).thenReturn(true);
        when(stale.deserialize(any(), any())).thenThrow(new IllegalStateException("Base item missing stat: damage"));
        final StatSerializationRegistry statRegistry = mock(StatSerializationRegistry.class);
        when(statRegistry.getAllDeserializers()).thenReturn((Map) Map.of(new NamespacedKey("test", "damage"), stale));
        final StatContainerSerializer serializer = new StatContainerSerializer(statRegistry);
        final PersistentDataContainer container = data.container();
        container.set(serializer.getKey(), PersistentDataType.LIST.dataContainers(), List.of(data.container()));
        final ItemInstance item = mock(ItemInstance.class);
        when(item.getBaseItem()).thenReturn(mock(BaseItem.class));

        final StatContainerComponent stats = serializer.deserialize(item, container);

        assertTrue(stats.getModifierStats().isEmpty());
    }

    @Test
    @DisplayName("loads even when one of its components cannot be read")
    void loadsEvenWhenOneOfItsComponentsCannotBeRead() {
        final ComponentSerializationRegistry registry = new ComponentSerializationRegistry();
        registry.register(new UnreadableTagSerializer());
        final BaseItem baseItem = mock(BaseItem.class);
        when(baseItem.shouldSerializeComponent(any())).thenReturn(true);
        final ItemInstance tagged = new ItemInstance(baseItem, data.stack(), registry).withComponent(new Tag("old"));

        final ItemInstance loaded = new ItemInstance(baseItem, tagged.getItemStack(), registry);

        assertTrue(loaded.getComponent(Tag.class).isEmpty());
    }

    @Test
    @DisplayName("keeps a rune this server does not know, in its socket")
    void keepsARuneThisServerDoesNotKnowInItsSocket() {
        final Socketable rune = mock(Socketable.class);
        when(rune.getKey()).thenReturn(GONE_RUNE);
        final SocketableRegistry runes = mock(SocketableRegistry.class);
        when(runes.getRune(GONE_RUNE)).thenReturn(Optional.empty());
        final RuneContainerSerializer serializer = new RuneContainerSerializer(runes);
        final PersistentDataContainer saved = data.container();
        serializer.serialize(new SocketableContainerComponent(2, List.of(rune)), saved);

        final SocketableContainerComponent loaded = serializer.deserialize(mock(ItemInstance.class), saved);
        final PersistentDataContainer resaved = data.container();
        serializer.serialize(loaded, resaved);

        assertEquals(1, loaded.getAvailablesockets());
        when(runes.getRune(GONE_RUNE)).thenReturn(Optional.of(rune));
        assertEquals(List.of(rune), serializer.deserialize(mock(ItemInstance.class), resaved).getSocketables());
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

    /** Saves the tag, and throws when reading it. */
    private static final class UnreadableTagSerializer implements ComponentSerializer<Tag>, ComponentDeserializer<Tag> {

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
            throw new IllegalStateException("Unknown tag");
        }

    }

}
