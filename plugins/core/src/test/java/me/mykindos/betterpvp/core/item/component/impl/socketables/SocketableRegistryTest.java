package me.mykindos.betterpvp.core.item.component.impl.socketables;

import me.mykindos.betterpvp.core.item.FakeItemData;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.serialization.RuneContainerSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("A socketable a plugin registers with core")
class SocketableRegistryTest {

    private static final NamespacedKey CORE_RUNE = new NamespacedKey("core", "core_rune");
    private static final NamespacedKey PLUGIN_RUNE = new NamespacedKey("champions", "plugin_rune");

    private final Socketable coreRune = socketable(CORE_RUNE);
    private final SocketableItem coreItem = item(coreRune);
    private final SocketableRegistry registry = new SocketableRegistry(Set.of(coreRune), Set.of(coreItem));
    private final Socketable pluginRune = socketable(PLUGIN_RUNE);
    private final SocketableItem pluginItem = item(pluginRune);

    @Test
    @DisplayName("is found by its key, with its item next to core's")
    void isFoundByItsKey() {
        registry.register(pluginRune, pluginItem);

        assertEquals(pluginRune, registry.getRune(PLUGIN_RUNE).orElseThrow());
        assertEquals(Set.of(coreItem, pluginItem), registry.getItems());
    }

    @Test
    @DisplayName("tells whoever listens that it was registered")
    void tellsListeners() {
        final List<SocketableItem> heard = new ArrayList<>();
        registry.addRegisterCallback(heard::add);

        registry.register(pluginRune, pluginItem);

        assertEquals(List.of(pluginItem), heard);
    }

    @Test
    @DisplayName("is refused with an item that holds another socketable")
    void isRefusedWithAnotherSocketablesItem() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(pluginRune, coreItem));
    }

    @Test
    @DisplayName("saves and loads on an item, not as an unknown rune")
    void savesAndLoadsOnAnItem() {
        registry.register(pluginRune, pluginItem);
        final FakeItemData data = new FakeItemData();
        final RuneContainerSerializer serializer = new RuneContainerSerializer(registry);
        final PersistentDataContainer saved = data.container();

        serializer.serialize(new SocketableContainerComponent(3, 3, List.of(coreRune, pluginRune)), saved);
        final SocketableContainerComponent loaded = serializer.deserialize(mock(ItemInstance.class), saved);

        assertEquals(List.of(coreRune, pluginRune), loaded.getSocketables());
        assertTrue(loaded.getUnknownRunes().isEmpty());
    }

    @Test
    @DisplayName("an item saved under an alias loads the socketable it points at, and saves its own key after")
    void anAliasLoadsAsItsSocketable() {
        final NamespacedKey old = new NamespacedKey("champions", "old_plugin_rune");
        registry.register(pluginRune, pluginItem);
        registry.registerAlias(old, pluginRune);
        final FakeItemData data = new FakeItemData();
        final RuneContainerSerializer serializer = new RuneContainerSerializer(registry);
        final PersistentDataContainer saved = data.container();
        serializer.serialize(new SocketableContainerComponent(2, 2, List.of(socketable(old), coreRune)), saved);

        final SocketableContainerComponent loaded = serializer.deserialize(mock(ItemInstance.class), saved);

        assertEquals(List.of(pluginRune, coreRune), loaded.getSocketables());
        assertTrue(loaded.getUnknownRunes().isEmpty());
        assertFalse(registry.getAllRunes().stream().anyMatch(rune -> rune.getKey().equals(old)));
        assertThrows(IllegalArgumentException.class, () -> registry.registerAlias(PLUGIN_RUNE, pluginRune));
    }

    private static Socketable socketable(NamespacedKey key) {
        final Socketable socketable = mock(Socketable.class);
        when(socketable.getKey()).thenReturn(key);
        when(socketable.getName()).thenReturn(key.getKey());
        return socketable;
    }

    private static SocketableItem item(Socketable socketable) {
        final SocketableItem item = mock(SocketableItem.class);
        when(item.getSocketable()).thenReturn(socketable);
        return item;
    }
}
