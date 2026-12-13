package me.mykindos.betterpvp.clans.clans.core.mailbox;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The clan mailbox, where items sent to a clan wait to be collected.
 */
public final class ClanMailboxFeature extends BaseFeature {

    @Inject
    ClanMailboxFeature(ClanMailboxListener clanMailboxListener) {
        listen(clanMailboxListener);
    }

}
