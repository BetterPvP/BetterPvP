package me.mykindos.betterpvp.core.imbuement;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import org.bukkit.NamespacedKey;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Bootstrap class for registering imbuement recipes.
 * This class is responsible for setting up all imbuement crafting recipes in the system.
 */
@Singleton
public class ImbuementRecipeBootstrap {

    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;
    private final ImbuementRecipeRegistry imbuementRecipeRegistry;
    private final Set<SocketableItem> socketables;

    @Inject
    ImbuementRecipeBootstrap(ItemRegistry itemRegistry, ItemFactory itemFactory,
                             ImbuementRecipeRegistry imbuementRecipeRegistry, Set<SocketableItem> socketables) {
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
        this.imbuementRecipeRegistry = imbuementRecipeRegistry;
        this.socketables = socketables;
    }

    public void register() {
        for (BaseItem alreadyRegistered : itemRegistry.getItems().values()) {
            registerRecipe(itemRegistry, alreadyRegistered, socketables);
        }

        itemRegistry.addRegisterCallback((key, item) -> registerRecipe(itemRegistry, item, socketables));
    }

    private void registerRecipe(ItemRegistry itemRegistry, BaseItem baseItem, Set<SocketableItem> socketables) {
        final Optional<SocketableContainerComponent> containerOpt = baseItem.getComponent(SocketableContainerComponent.class);
        if (containerOpt.isEmpty()) {
            return;
        }

        final NamespacedKey itemKey = Objects.requireNonNull(itemRegistry.getKey(baseItem));
        for (SocketableItem socketableItem : socketables) {
            if (socketableItem.getSocketable().canApply(baseItem)) {
                final NamespacedKey socketableKey = Objects.requireNonNull(itemRegistry.getKey(socketableItem));
                final String key = itemKey.getKey() + "_" + socketableKey.getKey();
                final NamespacedKey combinationKey = new NamespacedKey(itemKey.getNamespace(), key);
                imbuementRecipeRegistry.registerRecipe(combinationKey, new SocketableImbuementRecipe(itemFactory, baseItem, socketableItem));
            }
        }
    }
} 