package me.mykindos.betterpvp.core.item;

import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.item.model.VanillaItem;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("The item factory makes stacks that remember their item, and reads any stack back as an item")
class ItemFactoryTest {

    private ItemRegistry registry;
    private ItemFactory factory;
    private BaseItem sword;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        // MockBukkit fills its item registry on first use. Fill it here, before the registry's background loader
        // reaches it from another thread, or a material can intermittently read as not an item.
        Registry.ITEM.forEach(type -> { });
        registry = new ItemRegistry();
        // Vanilla fallbacks register in the background, and their outcome is not what these tests pin.
        registry.getVanillaItems().exceptionally(ex -> null).join();
        factory = new ItemFactory(registry, new ComponentSerializationRegistry());
        sword = new VanillaItem("Steel Sword", Material.IRON_SWORD, ItemRarity.RARE);
        registry.registerItem(new NamespacedKey("core", "steel_sword"), sword);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a created item carries its key and version, and reads back as the same item")
    void aCreatedItemReadsBack() {
        final ItemInstance created = factory.create(sword);
        final ItemStack stack = created.getItemStack();

        assertEquals("core:steel_sword", stack.getPersistentDataContainer()
                .get(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING));
        assertEquals(sword.hashCode(), stack.getPersistentDataContainer()
                .get(CoreNamespaceKeys.BASEITEM_HASHCODE_KEY, PersistentDataType.INTEGER));
        assertTrue(factory.isCustomItem(stack));
        assertTrue(factory.isUpToDate(created));
        assertSame(sword, factory.fromItemStack(stack).orElseThrow().getBaseItem());
        assertTrue(factory.isItemOfType(stack, sword));
        assertFalse(factory.isItemOfType(stack, factory.getFallbackItem(Material.IRON_SWORD)));
        assertEquals(Material.IRON_SWORD, factory.convertItemStack(stack).orElseThrow().getType());
    }

    @Test
    @DisplayName("builders run in order, persistent ones after the others, and the caller's last")
    void buildersRunInOrder() {
        final List<String> order = new ArrayList<>();
        factory.registerPersistentBuilder(instance -> {
            order.add("persistent");
        });
        factory.registerBuilder(instance -> {
            order.add("builder");
        });
        factory.registerPersistentBuilder(instance -> {
            order.add("second persistent");
            return instance;
        });

        factory.create(sword, instance -> order.add("caller"));
        assertEquals(List.of("builder", "persistent", "second persistent", "caller"), order);

        order.clear();
        final ItemInstance preview = factory.createPreview(sword);
        assertEquals(List.of("builder"), order);
        assertFalse(factory.isCustomItem(preview.getItemStack()));
        assertFalse(factory.isUpToDate(preview));

        assertThrows(NullPointerException.class,
                () -> factory.registerBuilder((Function<ItemInstance, ItemInstance>) null));
        assertThrows(NullPointerException.class,
                () -> factory.registerPersistentBuilder((Function<ItemInstance, ItemInstance>) null));
    }

    @Test
    @DisplayName("a plain vanilla item gets no tags, so it still stacks with ordinary items")
    void plainVanillaItemsStayPlain() {
        final BaseItem stick = factory.getFallbackItem(Material.STICK);

        final ItemStack stack = factory.create(stick).getItemStack();

        assertFalse(factory.isCustomItem(stack));
        assertTrue(stack.getPersistentDataContainer().isEmpty());
        assertEquals(ItemRarity.COMMON, factory.create(stick).getRarity());
    }

    @Test
    @DisplayName("stacks with no key, an unknown key or a malformed key read back as their material's fallback")
    void unknownStacksFallBack() {
        final BaseItem flint = new VanillaItem("Sharp Flint", Material.FLINT, ItemRarity.UNCOMMON);
        registry.registerFallbackItem(new NamespacedKey("core", "flint"), Material.FLINT, flint);

        assertSame(flint, factory.fromItemStack(new ItemStack(Material.FLINT)).orElseThrow().getBaseItem());
        assertEquals(Material.DIRT, factory.fromItemStack(new ItemStack(Material.DIRT)).orElseThrow()
                .getBaseItem().getModel().getType());
        assertSame(flint, factory.fromItemStack(tagged(Material.FLINT, "core:gone")).orElseThrow().getBaseItem());
        assertSame(flint, factory.fromItemStack(tagged(Material.FLINT, "Not A Key!")).orElseThrow().getBaseItem());
        assertTrue(factory.fromItemStack(new ItemStack(Material.AIR)).isEmpty());
        assertFalse(factory.isCustomItem(new ItemStack(Material.AIR)));
        assertFalse(factory.isItemOfType(new ItemStack(Material.AIR), flint));
        assertTrue(factory.isCustomItem(tagged(Material.FLINT, "core:gone")));
    }

    @Test
    @DisplayName("a stack's base item is the one it reads back as, without building the item")
    void baseItemMatchesTheReadItem() {
        final BaseItem flint = new VanillaItem("Sharp Flint", Material.FLINT, ItemRarity.UNCOMMON);
        registry.registerFallbackItem(new NamespacedKey("core", "flint"), Material.FLINT, flint);

        assertSame(sword, factory.getBaseItem(factory.create(sword).getItemStack()).orElseThrow());
        assertSame(flint, factory.getBaseItem(new ItemStack(Material.FLINT)).orElseThrow());
        assertSame(flint, factory.getBaseItem(tagged(Material.FLINT, "core:gone")).orElseThrow());
        assertSame(flint, factory.getBaseItem(tagged(Material.FLINT, "Not A Key!")).orElseThrow());
        assertTrue(factory.getBaseItem(new ItemStack(Material.AIR)).isEmpty());
    }

    @Test
    @DisplayName("an array of stacks reads back item by item, keeping its gaps")
    void arraysKeepTheirGaps() {
        final ItemStack[] stacks = {factory.create(sword).getItemStack(), null, new ItemStack(Material.AIR)};

        final List<ItemInstance> read = factory.fromArray(stacks);

        assertEquals(3, read.size());
        assertSame(sword, read.get(0).getBaseItem());
        assertNull(read.get(1));
        assertNull(read.get(2));
    }

    private static ItemStack tagged(Material material, String key) {
        final ItemStack stack = new ItemStack(material);
        stack.editPersistentDataContainer(pdc -> pdc.set(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING,
                key));
        return stack;
    }
}
