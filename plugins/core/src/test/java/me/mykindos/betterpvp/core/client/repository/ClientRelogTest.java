package me.mykindos.betterpvp.core.client.repository;

import com.github.benmanes.caffeine.cache.Cache;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.network.PlayerChanges;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushesFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.lang.reflect.Field;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The quit of one session never unloads the client a quick relog has just loaded. */
class ClientRelogTest {

    private final UUID id = UUID.randomUUID();
    private final Client client = mock(Client.class);
    private ClientManager manager;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws ReflectiveOperationException {
        MockBukkit.mock();
        when(client.getUniqueId()).thenReturn(id);
        when(client.isLoaded()).thenReturn(true);
        manager = new ClientManager(mock(Core.class), mock(ClientSQLLayer.class), mock(ClientLoads.class), mock(ClientWrites.class),
                mock(PlayerChanges.class),
                PlayerDataFlushesFixture.create());
        final Field store = ClientManager.class.getDeclaredField("store");
        store.setAccessible(true);
        ((Cache<UUID, Client>) store.get(manager)).put(id, client);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aSlowQuitFlushDoesNotUnloadTheClientARelogLoaded() {
        // The player quits, and their flush is slow
        final long session = manager.session(id);

        // They connect again before it lands, and pre-login loads them
        manager.loadOnline(id, "Steve").join();

        // The old flush lands and unloads what its session held
        manager.unload(client, session);

        assertTrue(manager.getStoredExact(id).isPresent());
    }

    @Test
    void aQuitThatUnloadsTheClientForgetsTheirSessionCount() {
        when(client.isLoaded()).thenReturn(false);
        manager.loadOnline(id, "Steve").join();
        final long session = manager.session(id);

        manager.unload(client, session);

        assertEquals(0L, manager.session(id));
    }
}
