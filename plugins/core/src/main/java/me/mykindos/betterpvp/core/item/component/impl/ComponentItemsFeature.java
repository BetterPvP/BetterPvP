package me.mykindos.betterpvp.core.item.component.impl;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.component.impl.blueprint.BlueprintItem;
import me.mykindos.betterpvp.core.item.component.impl.currency.GoldBars;

/**
 * Items that come with an item component of their own: gold bars, the currency, and blueprints, which hold crafting
 * recipes.
 */
public final class ComponentItemsFeature implements Feature {

    private final FeatureContent content;

    @Inject
    ComponentItemsFeature(BlueprintItem blueprint, GoldBars goldBars) {
        this.content = FeatureContent.builder().items(blueprint, goldBars).build();
    }

    @Override
    public FeatureContent content() {
        return content;
    }
}
