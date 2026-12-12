package me.mykindos.betterpvp.core.item;

import me.mykindos.betterpvp.core.item.component.ItemComponent;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

/**
 * An item factory that knows each item by its material, for menus that read what a player put in their slots.
 * An item's components are shared by every stack of its material, so a component a menu writes back is what the next
 * read of that material sees.
 */
public final class StubItems {

    private final ItemFactory factory = mock(ItemFactory.class);
    private final Map<Material, Kind> kinds = new EnumMap<>(Material.class);

    public StubItems() {
        when(factory.fromItemStack(any())).thenAnswer(invocation -> {
            final ItemStack stack = invocation.getArgument(0);
            final Kind kind = stack == null ? null : kinds.get(stack.getType());
            return kind == null ? Optional.empty() : Optional.of(kind.instance(stack));
        });
        when(factory.create(any(BaseItem.class))).thenAnswer(invocation -> create(invocation.getArgument(0)));
        when(factory.createPreview(any(BaseItem.class))).thenAnswer(invocation -> create(invocation.getArgument(0)));
    }

    private ItemInstance create(BaseItem base) {
        return kinds.entrySet().stream()
                .filter(entry -> entry.getValue().base == base)
                .findFirst()
                .map(entry -> entry.getValue().instance(new ItemStack(entry.getKey())))
                .orElseThrow(() -> new IllegalArgumentException("No stub item is made from " + base));
    }

    public ItemFactory factory() {
        return factory;
    }

    public StubItems add(Material material, ItemRarity rarity, BaseItem base, ItemComponent... components) {
        final Kind kind = new Kind(rarity, base);
        if (mockingDetails(base).isMock()) {
            when(base.getModel()).thenAnswer(invocation -> new ItemStack(material));
        }
        for (ItemComponent component : components) {
            kind.components.put(component.getClass(), component);
        }
        kinds.put(material, kind);
        return this;
    }

    public StubItems add(Material material, ItemRarity rarity, ItemComponent... components) {
        return add(material, rarity, mock(BaseItem.class), components);
    }

    /** The base item every stack of this material is made from. */
    public BaseItem base(Material material) {
        return kinds.get(material).base;
    }

    /** The component an item of this material has, after anything a menu wrote back. */
    public <T extends ItemComponent> Optional<T> component(Material material, Class<T> type) {
        return kinds.get(material).find(type);
    }

    private static final class Kind {

        private final ItemRarity rarity;
        private final BaseItem base;
        private final Map<Class<?>, ItemComponent> components = new LinkedHashMap<>();

        private Kind(ItemRarity rarity, BaseItem base) {
            this.rarity = rarity;
            this.base = base;
        }

        private <T extends ItemComponent> Optional<T> find(Class<T> type) {
            return components.values().stream().filter(type::isInstance).map(type::cast).findFirst();
        }

        private ItemInstance instance(ItemStack stack) {
            final ItemInstance instance = mock(ItemInstance.class);
            when(instance.getItemStack()).thenReturn(stack);
            when(instance.getRarity()).thenReturn(rarity);
            when(instance.getBaseItem()).thenReturn(base);
            when(instance.getComponent(any())).thenAnswer(invocation -> find(invocation.getArgument(0)));
            when(instance.withComponent(any())).thenAnswer(invocation -> {
                final ItemComponent component = invocation.getArgument(0);
                components.put(component.getClass(), component);
                return instance;
            });
            when(instance.createItemStack()).thenAnswer(invocation -> stack.clone());
            final ItemInstanceView view = mock(ItemInstanceView.class);
            when(view.get()).thenAnswer(invocation -> stack.clone());
            when(view.get(any())).thenAnswer(invocation -> stack.clone());
            when(view.get(any(), any())).thenAnswer(invocation -> stack.clone());
            when(instance.getView()).thenReturn(view);
            return instance;
        }
    }
}
