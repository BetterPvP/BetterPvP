package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import org.mockito.plugins.MockitoPlugins;
import org.mockito.Mockito;

import java.util.Optional;

/**
 * A client manager that answers every online search with one stored client, without a database or Mockito in the
 * way, for timings where a mock's own cost would swamp what is measured.
 */
public class StoredClients extends ClientManager {

    private static volatile Client stored;

    private StoredClients() {
        super(null, null, null, null, null, null); // never runs: made without a constructor call
    }

    /**
     * @return a manager whose searches all find {@code client}
     */
    public static ClientManager of(Client client) {
        stored = client;
        final MockitoPlugins plugins = Mockito.framework().getPlugins();
        return plugins.getDefaultPlugin(org.mockito.plugins.InstantiatorProvider2.class).getInstantiator(null)
                .newInstance(StoredClients.class);
    }

    @Override
    public SearchEngineBase<Client> search() {
        final Client client = stored;
        return new SearchEngineBase<>(id -> Optional.of(client), id -> Optional.empty(), id -> Optional.empty());
    }
}
