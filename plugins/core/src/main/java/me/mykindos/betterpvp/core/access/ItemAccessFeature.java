package me.mykindos.betterpvp.core.access;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.access.listener.ItemAccessListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Keeping players from using, hitting with or wearing items they don't have access to yet.
 */
public final class ItemAccessFeature extends BaseFeature {

    @Inject
    ItemAccessFeature(ItemAccessListener itemAccessListener) {
        listen(itemAccessListener);
    }
}
