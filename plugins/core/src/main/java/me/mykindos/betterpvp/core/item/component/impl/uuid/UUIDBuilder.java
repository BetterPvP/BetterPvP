package me.mykindos.betterpvp.core.item.component.impl.uuid;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.ItemFactory;

/**
 * Gives every important single-stack item its own id when it is made. The id lives on the item; its history is in
 * {@code item_events}, where {@code /search item} finds it.
 */
@Singleton
public class UUIDBuilder {

    @Inject
    UUIDBuilder(ItemFactory itemFactory) {
        itemFactory.registerPersistentBuilder(instance -> {
            if (instance.getRarity().isImportant() && instance.getItemStack().getMaxStackSize() <= 1) {
                return instance.withComponent(new UUIDProperty());
            }
            return instance;
        });
    }

}
