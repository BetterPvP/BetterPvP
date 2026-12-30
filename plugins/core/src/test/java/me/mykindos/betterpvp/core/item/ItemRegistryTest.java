package me.mykindos.betterpvp.core.item;

import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Items are registered by key, looked up by key, class or material")
class ItemRegistryTest {

    private static final NamespacedKey SWORD = new NamespacedKey("core", "steel_sword");

    private ItemRegistry registry;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        MockBukkitGaps.loadItemRegistry();
        registry = new ItemRegistry();
        registry.getVanillaItems().join();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an item that another one replaced under its key no longer has that key")
    void aReplacedItemLosesItsKey() {
        final BaseItem sword = item(Material.IRON_SWORD);
        final BaseItem replacement = item(Material.GOLDEN_SWORD);

        registry.registerItem(SWORD, sword);
        registry.registerItem(SWORD, replacement);

        assertEquals(SWORD, registry.getKey(replacement));
        assertNull(registry.getKey(sword));
    }

    @Test
    @DisplayName("a vanilla item has the key of its material")
    void aVanillaItemHasItsMaterialsKey() {
        assertEquals(Material.DIRT.getKey(), registry.getKey(registry.getFallbackItem(Material.DIRT)));
    }

    @Test
    @DisplayName("every vanilla item gets a fallback in the background")
    void everyVanillaItemGetsAFallback() {
        for (Material material : List.of(Material.IRON_SWORD, Material.FLINT, Material.DIRT, Material.STICK)) {
            assertEquals(material, registry.getFallbackItem(material).getModel().getType());
            assertTrue(registry.isRegistered(registry.getFallbackItem(material)));
        }
        assertNull(registry.getFallbackItem(Material.AIR));
    }

    @Test
    @DisplayName("a registered item is found by its key, its key's text and its class, and tells listeners")
    void aRegisteredItemIsFound() {
        final List<NamespacedKey> heard = new ArrayList<>();
        registry.addRegisterCallback((key, item) -> heard.add(key));
        final BaseItem sword = item(Material.IRON_SWORD);

        registry.registerItem(SWORD, sword);

        assertSame(sword, registry.getItem(SWORD));
        assertSame(sword, registry.getItem("core:steel_sword"));
        assertNull(registry.getItem("Not A Key!"));
        assertSame(sword, registry.getItemByClass(sword.getClass()));
        assertEquals(SWORD, registry.getKey(sword));
        assertTrue(registry.isRegistered(sword));
        assertEquals(List.of(SWORD), heard);
        assertTrue(registry.getItems().containsKey(SWORD));
        assertTrue(registry.getItemsSorted().containsKey(SWORD));
    }

    @Test
    @DisplayName("an alias loads as the item it points at, without being listed or becoming its key")
    void anAliasLoadsAsItsItem() {
        final BaseItem sword = item(Material.IRON_SWORD);
        final NamespacedKey old = new NamespacedKey("core", "old_steel_sword");
        registry.registerItem(SWORD, sword);

        registry.registerAlias(old, SWORD);

        assertSame(sword, registry.getItem(old));
        assertSame(sword, registry.getItem("core:old_steel_sword"));
        assertEquals(SWORD, registry.getKey(sword));
        assertFalse(registry.getItems().containsKey(old));
        assertThrows(IllegalArgumentException.class, () -> registry.registerAlias(SWORD, SWORD));
    }

    @Test
    @DisplayName("a second item under the same key replaces the first")
    void theSameKeyReplaces() {
        final BaseItem first = item(Material.IRON_SWORD);
        final BaseItem second = item(Material.IRON_SWORD);

        registry.registerItem(SWORD, first);
        registry.registerItem(SWORD, second);

        assertSame(second, registry.getItem(SWORD));
        assertNull(registry.getKey(first));
    }

    @Test
    @DisplayName("only something a player can hold can be registered")
    void onlyHoldableItemsRegister() {
        assertThrows(IllegalArgumentException.class, () -> registry.registerItem(SWORD, item(Material.AIR)));
        assertFalse(registry.getItems().containsKey(SWORD));
    }

    @Test
    @DisplayName("items with the same key name in different namespaces are both found by that name")
    void itemsAreFoundByNameAcrossNamespaces() {
        registry.registerItem(SWORD, item(Material.IRON_SWORD));
        registry.registerItem(new NamespacedKey("champions", "steel_sword"), item(Material.IRON_SWORD));
        registry.registerItem(new NamespacedKey("champions", "steel_axe"), item(Material.IRON_AXE));

        final Map<NamespacedKey, BaseItem> swords = registry.getItemsByKey("STEEL_SWORD");

        assertEquals(2, swords.size());
    }

    @Test
    @DisplayName("a fallback item answers for its material and is registered under its own key")
    void aFallbackItemAnswersForItsMaterial() {
        final BaseItem flint = item(Material.FLINT);
        final BaseItem better = item(Material.FLINT);

        registry.registerFallbackItem(new NamespacedKey("core", "flint"), Material.FLINT, flint);
        assertSame(flint, registry.getFallbackItem(Material.FLINT));
        assertSame(flint, registry.getItem(new NamespacedKey("core", "flint")));

        registry.registerFallbackItem(new NamespacedKey("core", "better_flint"), Material.FLINT, better);
        assertSame(better, registry.getFallbackItem(Material.FLINT));
        assertTrue(registry.isRegistered(flint));
    }

    private static BaseItem item(Material material) {
        final BaseItem item = mock(BaseItem.class);
        final ItemStack model = mock(ItemStack.class);
        when(model.getType()).thenReturn(material);
        when(item.getModel()).thenReturn(model);
        return item;
    }
}
