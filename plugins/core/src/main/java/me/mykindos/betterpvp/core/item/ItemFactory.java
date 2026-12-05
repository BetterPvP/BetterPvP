package me.mykindos.betterpvp.core.item;

import com.google.common.base.Preconditions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.item.model.VanillaItem;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Factory for creating ItemInstance objects from BaseItems or ItemStacks.
 * Also provides builder methods for convenient item creation and editing.
 */
@Singleton
@CustomLog
public class ItemFactory {

    @Getter
    private final ItemRegistry itemRegistry;
    private final ComponentSerializationRegistry serializationRegistry;
    private final List<Function<ItemInstance, ItemInstance>> builders = new ArrayList<>();
    private final List<Function<ItemInstance, ItemInstance>> persistentBuilders = new ArrayList<>();

    @Inject
    ItemFactory(ItemRegistry itemRegistry, ComponentSerializationRegistry serializationRegistry) {
        this.itemRegistry = itemRegistry;
        this.serializationRegistry = serializationRegistry;
    }

    /**
     * Registers a builder that will be applied to every ItemInstance produced by this factory,
     * including display previews. Use this for builders that affect visible state
     * (display name, lore, model, durability, etc.) or attach pure data components without side effects.
     *
     * @param builder The consumer to apply to each ItemInstance
     */
    public void registerBuilder(@NotNull Consumer<@NotNull ItemInstance> builder) {
        registerBuilder(itemInstance -> {
            builder.accept(itemInstance);
            return itemInstance;
        });
    }

    /**
     * @see #registerBuilder(Consumer)
     */
    public void registerBuilder(@NotNull Function<@NotNull ItemInstance, @NotNull ItemInstance> builder) {
        Preconditions.checkNotNull(builder, "Builder cannot be null");
        builders.add(builder);
    }

    /**
     * Registers a builder that runs only for live ItemInstances ({@link #create}), never for previews
     * ({@link #createPreview}). Use this for builders with side effects on persistent state,
     * registries, or external systems (e.g. UUID assignment + DB save).
     *
     * @param builder The consumer to apply to each live ItemInstance
     */
    public void registerPersistentBuilder(@NotNull Consumer<@NotNull ItemInstance> builder) {
        registerPersistentBuilder(itemInstance -> {
            builder.accept(itemInstance);
            return itemInstance;
        });
    }

    /**
     * @see #registerPersistentBuilder(Consumer)
     */
    public void registerPersistentBuilder(@NotNull Function<@NotNull ItemInstance, @NotNull ItemInstance> builder) {
        Preconditions.checkNotNull(builder, "Builder cannot be null");
        persistentBuilders.add(builder);
    }

    /**
     * Creates a new ItemInstance from a BaseItem (fresh instance). The fresh instance copies the
     * components from the BaseItem, so the BaseItem acts as a template for the ItemInstance.
     * Only components that the BaseItem says should be serialized will be persisted in the ItemStack.
     *
     * @param baseItem The base item to instantiate
     * @param builder A consumer to modify the ItemInstance after creation, which can be used to set additional properties like
     *                components or stats.
     * @return The new ItemInstance
     */
    @Contract(pure = true)
    public ItemInstance create(@NotNull BaseItem baseItem, @NotNull Consumer<@NotNull ItemInstance> builder) {
//        Preconditions.checkArgument(itemRegistry.isRegistered(baseItem), "BaseItem must be registered in the ItemRegistry");

        // Apply all builders and serialize components
        ItemInstance instance = new ItemInstance(baseItem, baseItem.getModel().clone(), serializationRegistry);
        for (Function<ItemInstance, ItemInstance> builder1 : builders) {
            instance = builder1.apply(instance);
        }
        for (Function<ItemInstance, ItemInstance> persistentBuilder : persistentBuilders) {
            instance = persistentBuilder.apply(instance);
        }
        instance.serializeAllComponentsToItemStack();

        // Add necessary versioning and custom item tags ONLY to items
        // that arent fallback with no custom data
        final ItemStack itemStack = instance.getItemStack();
        final BaseItem fallback = getFallbackItem(itemStack.getType());
        itemStack.editPersistentDataContainer(pdc -> {
            if (pdc.isEmpty() & fallback.equals(baseItem)) {
                // Fallback items do not need to be serialized
                // unless their PDC is not empty
                return;
            }

            pdc.set(CoreNamespaceKeys.BASEITEM_HASHCODE_KEY, PersistentDataType.INTEGER, baseItem.hashCode());

            // Some items do not have a key, like vanilla items.
            // These do not need to be serialized.
            final NamespacedKey key = itemRegistry.getKey(baseItem);
            if (key != null) {
                pdc.set(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING, key.toString());
            }
        });
        builder.accept(instance);
        return instance;
    }
    
    /**
     * Creates a new ItemInstance from a BaseItem (fresh instance).
     * @param baseItem The base item to instantiate
     * @return The new ItemInstance
     * @see #create(BaseItem, Consumer)
     */
    @Contract(pure = true)
    public ItemInstance create(@NotNull BaseItem baseItem) {
        return create(baseItem, itemInstance -> {
            // No additional actions needed
        });
    }

    /**
     * Creates a display-only ItemInstance from a BaseItem. Applies only builders registered via
     * {@link #registerBuilder}, skipping persistent builders ({@link #registerPersistentBuilder})
     * and the PDC fallback-tagging that {@link #create} performs. Use this for previews like the
     * item viewer GUI, where the resulting ItemStack is rendered but never re-read or persisted.
     *
     * @param baseItem The base item to instantiate
     * @return A preview ItemInstance with no persistent side effects
     */
    @Contract(pure = true)
    public ItemInstance createPreview(@NotNull BaseItem baseItem) {
        ItemInstance instance = new ItemInstance(baseItem, baseItem.getModel().clone(), serializationRegistry);
        for (Function<ItemInstance, ItemInstance> builder : builders) {
            instance = builder.apply(instance);
        }
        instance.serializeAllComponentsToItemStack();
        return instance;
    }

    /**
     * Reads an ItemStack and creates an ItemInstance for it, if possible.
     * Components are automatically deserialized by the ItemInstance constructor.
     * 
     * @param stack The ItemStack to read
     * @return The ItemInstance, or empty if not a recognized custom item
     */
    @Contract(pure = true)
    public Optional<ItemInstance> fromItemStack(@NotNull ItemStack stack) {
        // Create ItemInstance - it will automatically deserialize components from the ItemStack
        return getBaseItem(stack).map(baseItem -> new ItemInstance(baseItem, stack, serializationRegistry));
    }

    /**
     * The BaseItem a stack is of, the same one {@link #fromItemStack(ItemStack)} builds its instance from, without
     * building the instance. It only reads the stack's custom item key, so it suits checks made too often to resolve
     * the whole item each time.
     *
     * @param stack The ItemStack to read
     * @return The stack's BaseItem, or its fallback item if it is not a registered custom item; empty for air
     */
    @Contract(pure = true)
    public Optional<BaseItem> getBaseItem(@NotNull ItemStack stack) {
        if (stack.getType() == Material.AIR) {
            return Optional.empty(); // No item to read
        }

        final String id = stack.getPersistentDataContainer().get(CoreNamespaceKeys.CUSTOM_ITEM_KEY,
                PersistentDataType.STRING);
        final NamespacedKey key = id == null ? null : NamespacedKey.fromString(id);
        final BaseItem baseItem = key == null ? null : itemRegistry.getItem(key);
        return Optional.of(baseItem == null ? getFallbackItem(stack) : baseItem);
    }

    /**
     * Checks if the given ItemStack is of a specific BaseItem type.
     * @param stack The ItemStack to check
     * @param item The BaseItem to compare against
     * @return true if the ItemStack is of the specified BaseItem type, false otherwise
     */
    public boolean isItemOfType(@NotNull ItemStack stack, BaseItem item) {
        Preconditions.checkNotNull(stack, "ItemStack cannot be null");
        Preconditions.checkNotNull(item, "BaseItem cannot be null");
        if (stack.getType() == Material.AIR) {
            return false; // No item to check
        }
        return fromItemStack(stack)
                .map(instance -> instance.getBaseItem().equals(item))
                .orElse(false);
    }

    /**
     * Gets the BaseItem for a given ItemStack.
     * @param stack The ItemStack to read
     * @return The BaseItem associated with the ItemStack, or a fallback item if not registered
     */
    public BaseItem getFallbackItem(@NotNull ItemStack stack) {
        final Material type = stack.getType();
        Preconditions.checkArgument(type.isItem(), "ItemStack cannot be air");
        // Fallback instance for items that are not registered
        BaseItem fallbackItem = itemRegistry.getFallbackItem(type);
        if (fallbackItem == null) {
            fallbackItem = new VanillaItem(type, ItemRarity.COMMON);
        }
        return fallbackItem;
    }

    /**
     * Gets the BaseItem for a given Material type.
     * @param type The Material type to read
     * @return The BaseItem associated with the Material type, or a fallback item if not registered
     */
    public BaseItem getFallbackItem(@NotNull Material type) {
        return getFallbackItem(new ItemStack(type));
    }

    /**
     * Gets all instances of {@link ItemInstance} from an array of ItemStacks.
     * @param stacks The array of ItemStacks to read
     * @return A set of ItemInstances created from the ItemStacks
     */
    @Contract(pure = true)
    public List<ItemInstance> fromArray(@Nullable ItemStack @NotNull [] stacks) {
        List<ItemInstance> instances = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (stack != null) {
                final ItemInstance instance = fromItemStack(stack).orElse(null);
                instances.add(instance);
            } else {
                instances.add(null);
            }
        }
        return instances;
    }

    // Make a function that takes in an itemstack, converts it to an item instance, then gets the item stack from the item instance
    /**
     * Converts an ItemStack to an ItemInstance, then back to an ItemStack.
     * @param itemStack The ItemStack to convert
     * @return The ItemStack representation of the ItemInstance
     */
    @Contract(pure = true)
    public @NotNull Optional<ItemStack> convertItemStack(@NotNull ItemStack itemStack) {
        Preconditions.checkNotNull(itemStack, "ItemStack cannot be null");
        return fromItemStack(itemStack).map(ItemInstance::createItemStack);
    }

    /**
     * Checks if the BaseItem hashCode matches the value stored in the ItemStack's PersistentDataContainer.
     * @return true if up to date, false otherwise
     */
    public boolean isUpToDate(@NotNull ItemInstance instance) {
        Preconditions.checkNotNull(instance, "ItemInstance cannot be null");
        ItemStack stack = instance.createItemStack();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        Integer hashCode = pdc.get(CoreNamespaceKeys.BASEITEM_HASHCODE_KEY, PersistentDataType.INTEGER);
        if (hashCode == null) {
            return false; // No hash code means it's not up to date
        }
        // todo: UPDATE ITEMS WHENEVER THEYRE CHECKED FOR VERSION
        return hashCode.equals(instance.getBaseItem().hashCode());
    }

    /**
     * Checks if the given ItemStack is a custom item.
     * @param stack The ItemStack to check
     * @return true if the ItemStack is a custom item, false otherwise
     */
    public boolean isCustomItem(@NotNull ItemStack stack) {
        Preconditions.checkNotNull(stack, "ItemStack cannot be null");
        if (stack.getType() == Material.AIR) {
            return false; // No item to check
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false; // No metadata means it's not a custom item
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.has(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING);
    }
}