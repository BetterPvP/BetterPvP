package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Clan bank deposits and withdrawals.
 */
public final class ClanBankFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanBankFeature(ClanBankListener clanBankListener) {
        this.listeners = List.of(clanBankListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
