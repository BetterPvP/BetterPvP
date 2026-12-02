package me.mykindos.betterpvp.core.item;

import me.mykindos.betterpvp.core.inventory.gui.Gui;
import me.mykindos.betterpvp.core.inventory.item.Item;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;

/**
 * Reads the names menus give their items, with translation keys in place of text, as tests load no translations.
 */
public final class ItemNames {

    private static final PlainTextComponentSerializer KEYS = PlainTextComponentSerializer.builder()
            .flattener(ComponentFlattener.basic().toBuilder()
                    .mapper(TranslatableComponent.class, TranslatableComponent::key)
                    .build())
            .build();

    private ItemNames() {
    }

    /** The name of the item a menu draws in a slot, before it's translated for a viewer. */
    public static String in(Gui gui, int slot) {
        final Item item = gui.getItem(slot);
        return item == null ? "" : of(item.getItemProvider().get());
    }

    public static String of(ItemStack stack) {
        final Component name = stack.getItemMeta().displayName();
        return name == null ? "" : KEYS.serialize(name);
    }

    public static String of(Component component) {
        return KEYS.serialize(component);
    }
}
