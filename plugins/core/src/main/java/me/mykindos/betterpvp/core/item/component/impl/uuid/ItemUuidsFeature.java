package me.mykindos.betterpvp.core.item.component.impl.uuid;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Gives unique items their UUID and follows each one as it moves between players, containers and the world.
 */
public final class ItemUuidsFeature extends BaseFeature {

    @Inject
    ItemUuidsFeature(UUIDBuilder builder, UUIDController controller, UuidHolderListener holders,
                     UuidInventoryListener inventories, UuidWorldListener world) {
        // The builder adds its item builder when built, so taking it is all it needs
        listen(holders, inventories, world);
        tick(controller);
    }
}
