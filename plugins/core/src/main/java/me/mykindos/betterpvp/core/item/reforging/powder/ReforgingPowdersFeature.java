package me.mykindos.betterpvp.core.item.reforging.powder;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The powders that bias a reforge towards force, haste, swiftness or vitality.
 */
public final class ReforgingPowdersFeature extends BaseFeature {

    @Inject
    ReforgingPowdersFeature(ForcePowder force, HastePowder haste, SwiftnessPowder swiftness, VitalityPowder vitality) {
        provide().items(force, haste, swiftness, vitality);
    }
}
