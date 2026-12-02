package me.mykindos.betterpvp.core.item.reforging.powder;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;

/**
 * The powders that bias a reforge towards force, haste, swiftness or vitality.
 */
public final class ReforgingPowdersFeature implements Feature {

    private final FeatureContent content;

    @Inject
    ReforgingPowdersFeature(ForcePowder force, HastePowder haste, SwiftnessPowder swiftness, VitalityPowder vitality) {
        this.content = FeatureContent.builder().items(force, haste, swiftness, vitality).build();
    }

    @Override
    public FeatureContent content() {
        return content;
    }
}
