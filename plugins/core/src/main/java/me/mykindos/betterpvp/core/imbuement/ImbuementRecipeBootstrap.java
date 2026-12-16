package me.mykindos.betterpvp.core.imbuement;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import org.bukkit.NamespacedKey;

/**
 * Gives the Imbuement Pedestal a socketing recipe for every pair of an item with sockets and a socketable it can
 * hold.
 * <p>
 * Items and socketables can arrive in either order and at any time, as plugins register theirs: each pair gets its
 * recipe once both are registered.
 */
@Singleton
public class ImbuementRecipeBootstrap {

    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;
    private final ImbuementRecipeRegistry imbuementRecipeRegistry;
    private final SocketableRegistry socketableRegistry;

    @Inject
    ImbuementRecipeBootstrap(ItemRegistry itemRegistry, ItemFactory itemFactory,
                             ImbuementRecipeRegistry imbuementRecipeRegistry, SocketableRegistry socketableRegistry) {
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
        this.imbuementRecipeRegistry = imbuementRecipeRegistry;
        this.socketableRegistry = socketableRegistry;
    }

    public void register() {
        for (BaseItem alreadyRegistered : itemRegistry.getItems().values()) {
            registerHolder(alreadyRegistered);
        }

        itemRegistry.addRegisterCallback((key, item) -> {
            registerHolder(item);
            // A plugin may register its socketable before its feature content registers the item
            if (item instanceof SocketableItem socketableItem
                    && socketableRegistry.getItems().contains(socketableItem)) {
                registerSocketable(socketableItem);
            }
        });
        socketableRegistry.addRegisterCallback(this::registerSocketable);
    }

    /** Adds the recipes of an item that may have sockets, for every socketable it can hold. */
    private void registerHolder(BaseItem holder) {
        if (holder.getComponent(SocketableContainerComponent.class).isEmpty()) {
            return;
        }
        for (SocketableItem socketableItem : socketableRegistry.getItems()) {
            registerRecipe(holder, socketableItem);
        }
    }

    /** Adds the recipes of a socketable, for every registered item that can hold it. */
    private void registerSocketable(SocketableItem socketableItem) {
        for (BaseItem holder : itemRegistry.getItems().values()) {
            if (holder.getComponent(SocketableContainerComponent.class).isPresent()) {
                registerRecipe(holder, socketableItem);
            }
        }
    }

    private void registerRecipe(BaseItem holder, SocketableItem socketableItem) {
        // Only the fixed fit is checked here. A socketable's refusal, such as an augment that changes none of the
        // item's skills, can lift after registration (skills load after augments, and augments reload), so the
        // recipe checks it each time instead: the pedestal when it matches, recipe lookups through isListed().
        if (!socketableItem.getSocketable().canApply(holder)) {
            return;
        }
        final NamespacedKey itemKey = itemRegistry.getKey(holder);
        final NamespacedKey socketableKey = itemRegistry.getKey(socketableItem);
        if (itemKey == null || socketableKey == null) {
            // Its item isn't registered yet: the recipe is added when it is
            return;
        }
        final String key = itemKey.getKey() + "_" + socketableKey.getKey();
        final NamespacedKey combinationKey = new NamespacedKey(itemKey.getNamespace(), key);
        imbuementRecipeRegistry.registerRecipe(combinationKey, new SocketableImbuementRecipe(itemFactory, holder, socketableItem));
    }
}
