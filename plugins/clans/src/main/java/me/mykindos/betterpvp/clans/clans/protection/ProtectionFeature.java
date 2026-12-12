package me.mykindos.betterpvp.clans.clans.protection;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * PvP protection, which is held while a player is in a safe zone, and keeping players out of territory that is
 * neither safe nor their own.
 */
public final class ProtectionFeature extends BaseFeature {

    @Inject
    ProtectionFeature(ClansProtectionListener protectionListener) {
        listen(protectionListener);
    }

}
