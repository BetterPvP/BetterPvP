package me.mykindos.betterpvp.core.menu;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/**
 * Reads what a menu item shows as plain text. Translated text reads as its key, since items keep their text
 * unresolved until it is sent.
 */
public final class MenuText {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.builder()
            .flattener(ComponentFlattener.basic().toBuilder()
                    .mapper(TranslatableComponent.class, TranslatableComponent::key)
                    .build())
            .build();

    private MenuText() {
    }

    public static String name(ItemStack item) {
        final ItemMeta meta = item.getItemMeta();
        final Component name = meta.hasDisplayName() ? meta.displayName() : meta.itemName();
        return plain(name);
    }

    public static List<String> lore(ItemStack item) {
        final List<Component> lore = item.getItemMeta().lore();
        return lore == null ? List.of() : lore.stream().map(MenuText::plain).toList();
    }

    public static String plain(Component component) {
        return component == null ? "" : PLAIN.serialize(component);
    }
}
