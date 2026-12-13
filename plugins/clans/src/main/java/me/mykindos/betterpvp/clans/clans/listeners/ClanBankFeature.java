package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Clan bank deposits and withdrawals.
 */
public final class ClanBankFeature extends BaseFeature {

    @Inject
    ClanBankFeature(ClanBankListener clanBankListener) {
        listen(clanBankListener);
    }

}
