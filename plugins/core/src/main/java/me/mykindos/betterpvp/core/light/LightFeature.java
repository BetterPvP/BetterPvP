package me.mykindos.betterpvp.core.light;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.light.listener.LightListener;

/**
 * Light sources carried by players and items.
 */
public final class LightFeature extends BaseFeature {

    @Inject
    LightFeature(LightListener lightListener) {
        listen(lightListener);
    }
}
