package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The crystal that marks and defends a clan's core.
 */
public final class ClanCoreCrystalFeature extends BaseFeature {

    @Inject
    ClanCoreCrystalFeature(ClanCoreCrystalListener clanCoreCrystalListener) {
        listen(clanCoreCrystalListener);
    }

}
