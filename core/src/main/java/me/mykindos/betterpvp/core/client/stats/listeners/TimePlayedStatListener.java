package me.mykindos.betterpvp.core.client.stats.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.listener.BPvPListener;

@Singleton
@BPvPListener
public class TimePlayedStatListener extends TimedStatListener {
    @Inject
    TimePlayedStatListener(ClientManager clientManager) {
        super(clientManager);
    }

    @Override
    public void onUpdate(Client client, long deltaTime) {
        client.getStatContainer().incrementStat(ClientStat.TIME_PLAYED, deltaTime);
    }
}
