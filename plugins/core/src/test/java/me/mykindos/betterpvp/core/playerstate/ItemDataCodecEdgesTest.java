package me.mykindos.betterpvp.core.playerstate;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Persistent data the codec can't describe is left out rather than breaking the item, and saved data it can't read
 * back is skipped the same way. Lists of nested containers survive the trip.
 */
@DisplayName("An item's persistent data at the edges")
class ItemDataCodecEdgesTest {

    private static final NamespacedKey KEPT = new NamespacedKey("betterpvp", "kept");

    private ItemDataCodec codec;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        final ItemFactory items = mock(ItemFactory.class, RETURNS_DEEP_STUBS);
        when(items.getItemRegistry().getItem(any(NamespacedKey.class))).thenReturn(null);
        when(items.getFallbackItem(any(Material.class))).thenAnswer(invocation -> {
            final BaseItem fallback = mock(BaseItem.class);
            when(fallback.getModel()).thenReturn(new ItemStack(invocation.<Material>getArgument(0)));
            return fallback;
        });
        codec = new ItemDataCodec(items);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a list of nested containers comes back with each container's data")
    void listOfContainers() {
        final ItemStack item = new ItemStack(Material.BOOK);
        final NamespacedKey pages = new NamespacedKey("betterpvp", "pages");
        final NamespacedKey line = new NamespacedKey("betterpvp", "line");
        item.editPersistentDataContainer(data -> {
            final PersistentDataContainer first = data.getAdapterContext().newPersistentDataContainer();
            first.set(line, PersistentDataType.STRING, "one");
            final PersistentDataContainer second = data.getAdapterContext().newPersistentDataContainer();
            second.set(line, PersistentDataType.STRING, "two");
            data.set(pages, PersistentDataType.LIST.dataContainers(), List.of(first, second));
        });

        final ItemStack back = codec.decode(codec.encode(item));

        final List<PersistentDataContainer> read = back.getPersistentDataContainer()
                .get(pages, PersistentDataType.LIST.dataContainers());
        assertEquals(List.of("one", "two"), read.stream().map(page -> page.get(line, PersistentDataType.STRING)).toList());
    }

    @Test
    @DisplayName("a list of a kind the codec doesn't describe is left out, and the rest is kept")
    void unsupportedList() {
        final ItemStack item = new ItemStack(Material.BOOK);
        final NamespacedKey numbers = new NamespacedKey("betterpvp", "numbers");
        item.editPersistentDataContainer(data -> {
            data.set(numbers, PersistentDataType.LIST.integers(), List.of(1, 2));
            data.set(KEPT, PersistentDataType.STRING, "yes");
        });

        final JsonObject encoded = codec.encode(item);
        final ItemStack back = codec.decode(encoded);

        assertFalse(encoded.getAsJsonObject("data").has(numbers.toString()));
        assertFalse(back.getPersistentDataContainer().has(numbers));
        assertEquals("yes", back.getPersistentDataContainer().get(KEPT, PersistentDataType.STRING));
    }

    @Test
    @DisplayName("saved data under a key that isn't one, or of a type it doesn't know, is skipped")
    void unreadableSavedData() {
        final ItemStack item = new ItemStack(Material.BOOK);
        item.editPersistentDataContainer(data -> data.set(KEPT, PersistentDataType.STRING, "yes"));
        final JsonObject encoded = codec.encode(item);
        final JsonObject mystery = new JsonObject();
        mystery.addProperty("t", "mystery");
        mystery.add("v", new JsonPrimitive(1));
        encoded.getAsJsonObject("data").add("betterpvp:mystery", mystery);
        encoded.getAsJsonObject("data").add("Not A Key!", mystery.deepCopy());

        final ItemStack back = codec.decode(encoded);

        assertEquals(1, back.getPersistentDataContainer().getKeys().size());
        assertTrue(back.getPersistentDataContainer().has(KEPT));
    }
}
