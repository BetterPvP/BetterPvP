package me.mykindos.betterpvp.core.cooldowns;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.cooldowns.persistent.PersistentCooldownService;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Counting cooldowns down, telling players when one is ready, and keeping the ones that outlast a logout.
 */
public final class CooldownsFeature extends BaseFeature {

    @Inject
    CooldownsFeature(CooldownListener cooldownListener, PersistentCooldownService persistentCooldownService) {
        listen(cooldownListener);
        tick(persistentCooldownService);
    }
}
