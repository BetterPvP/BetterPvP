package me.mykindos.betterpvp.core.item;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.recipe.minecraft.MinecraftCraftingRecipeAdapter;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;

import java.util.Collection;

/**
 * Registers items with the item registry. Features' items come through {@link #load(BPvPPlugin, Collection)} on the
 * instance in {@code CoreServices}.
 */
@CustomLog
@Singleton
public final class ItemLoader {

    private final ItemRegistry itemRegistry;
    private final MinecraftCraftingRecipeAdapter adapter;

    @Inject
    ItemLoader(ItemRegistry itemRegistry, MinecraftCraftingRecipeAdapter adapter) {
        this.itemRegistry = itemRegistry;
        this.adapter = adapter;
    }

    /**
     * Registers items that were already built, keyed by the {@code @ItemKey} on each class, and applies
     * {@code plugin}'s recipe disables.
     */
    public void load(BPvPPlugin plugin, Collection<BaseItem> items) {
        for (BaseItem item : items) {
            final Class<?> itemClazz = item.getClass();
            final ItemKey itemKey = itemClazz.getAnnotation(ItemKey.class);
            final NamespacedKey namespacedKey = itemKey == null ? null : NamespacedKey.fromString(itemKey.value());
            if (namespacedKey == null) {
                log.warn("Could not load item " + itemClazz.getSimpleName() + "! Missing or invalid @ItemKey").submit();
                continue;
            }

            if (itemClazz.isAnnotationPresent(FallbackItem.class)) {
                registerFallbackItem(namespacedKey, item, itemClazz.getAnnotation(FallbackItem.class));
            } else {
                itemRegistry.registerItem(namespacedKey, item);
            }
        }

        adapter.disableRecipesFromConfig(plugin);
    }

    private void registerFallbackItem(NamespacedKey namespacedKey, BaseItem item, FallbackItem annotation) {
        registerFallbackItem(namespacedKey, item, annotation.value(), annotation.keepRecipes());
    }

    public void registerFallbackItem(NamespacedKey namespacedKey, BaseItem baseItem, Material material, boolean keepRecipe) {
        itemRegistry.registerFallbackItem(namespacedKey, material, baseItem);
        // keepRecipe=true: do nothing — the ServerLoad pass in CraftingRecipeRegistry.registerMinecraftDefaults()
        // will convert this material's recipes against the final fallback registry, which is what we want.
        // keepRecipe=false: mark the recipes as disabled so the ServerLoad pass skips them.
        if (!keepRecipe) {
            adapter.disableRecipesFor(material);
        }
    }

}
