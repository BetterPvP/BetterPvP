package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The void world players wait in, kept safe and still.
 */
public final class VoidWorldFeature extends BaseFeature {

    @Inject
    VoidWorldFeature(VoidWorldListener voidWorldListener) {
        listen(voidWorldListener);
    }

}
