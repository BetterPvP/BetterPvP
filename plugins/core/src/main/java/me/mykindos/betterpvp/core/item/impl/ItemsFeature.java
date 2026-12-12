package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.BaseItem;

import java.util.Set;

/**
 * Core's items: weapons, tools and materials, with the recipes each one registers.
 */
public final class ItemsFeature extends BaseFeature {

    @Inject
    ItemsFeature(@CoreItems Set<BaseItem> items) {
        reloadAny(items);
        provide().items(items);
    }
}
