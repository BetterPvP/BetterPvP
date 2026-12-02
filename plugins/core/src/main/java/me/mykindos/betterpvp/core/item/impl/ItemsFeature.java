package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;

import java.util.Collection;
import java.util.Set;

/**
 * Core's items: weapons, tools and materials, with the recipes each one registers.
 */
public final class ItemsFeature implements Feature {

    private final Set<BaseItem> items;

    @Inject
    ItemsFeature(@CoreItems Set<BaseItem> items) {
        this.items = items;
    }

    /** Items with settings of their own reload with the plugin. */
    @Override
    public Collection<Reloadable> reloadables() {
        return items.stream()
                .filter(Reloadable.class::isInstance)
                .map(Reloadable.class::cast)
                .toList();
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(items.toArray(BaseItem[]::new)).build();
    }
}
