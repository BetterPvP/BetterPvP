package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * A clan from creation to disbanding: membership, invites, alliances, logins, chat, banners, stats, experience and the properties clans keep.
 */
public final class ClanLifecycleFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanLifecycleFeature(ClanEventListener clanEventListener, ClanMembershipListener clanMembershipListener,
                         ClanRelationsListener clanRelationsListener, ClanTerritoryListener clanTerritoryListener,
                         ClanCoreListener clanCoreListener, ClanLoginListener clanLoginListener,
                         ClanPartyListener clanPartyListener, ClanPropertyListener clanPropertyListener,
                         ClanStatListener clanStatListener, ClanExperienceListener clanExperienceListener,
                         ClanBannerListener clanBannerListener, ClansChatListener clansChatListener) {
        this.listeners = List.of(clanEventListener, clanMembershipListener, clanRelationsListener,
                clanTerritoryListener, clanCoreListener, clanLoginListener, clanPartyListener, clanPropertyListener,
                clanStatListener, clanExperienceListener, clanBannerListener, clansChatListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
