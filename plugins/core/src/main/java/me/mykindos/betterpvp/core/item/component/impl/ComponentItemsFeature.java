package me.mykindos.betterpvp.core.item.component.impl;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.component.impl.blueprint.BlueprintItem;
import me.mykindos.betterpvp.core.item.component.impl.currency.GoldBars;

/**
 * Items that come with an item component of their own: gold bars, the currency, and blueprints, which hold crafting
 * recipes.
 */
public final class ComponentItemsFeature extends BaseFeature {

    @Inject
    ComponentItemsFeature(BlueprintItem blueprint, GoldBars goldBars) {
        provide().items(blueprint, goldBars);
    }
}
