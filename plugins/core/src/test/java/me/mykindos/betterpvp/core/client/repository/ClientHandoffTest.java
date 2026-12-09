package me.mykindos.betterpvp.core.client.repository;

import com.github.benmanes.caffeine.cache.Cache;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.network.PlayerChanges;
import me.mykindos.betterpvp.core.framework.customtypes.MyConcurrentHashMap;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushesFixture;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The server a player moves to reads their client again once it owns them, and fences its writes by that lease. */
class ClientHandoffTest {

    private final UUID id = UUID.randomUUID();
    private final ClientLoads loads = mock(ClientLoads.class);
    private final ClientWrites writes = mock(ClientWrites.class);
    private final Client held = mock(Client.class);
    private ClientManager manager;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws ReflectiveOperationException {
        MockBukkit.mock();
        when(writes.flush(any(UUID.class), anyBoolean())).thenReturn(CompletableFuture.completedFuture(null));
        when(held.getUniqueId()).thenReturn(id);
        when(held.getProperties()).thenReturn(new MyConcurrentHashMap<>());
        when(held.getGamer()).thenReturn(new Gamer(1L, id.toString()));
        manager = new ClientManager(mock(Core.class), mock(ClientSQLLayer.class), loads, writes, mock(PlayerChanges.class), PlayerDataFlushesFixture.create());

        // Loaded before the claim, as the pre-login chain does
        final Field store = ClientManager.class.getDeclaredField("store");
        store.setAccessible(true);
        ((Cache<UUID, Client>) store.get(manager)).put(id, held);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theClientIsReadAgainOnceTheLeaseIsHeld() {
        final Client written = mock(Client.class);
        when(loads.byUuid(id)).thenReturn(Optional.of(written));

        manager.arrived(id, 42).join();

        verify(held).copy(written);
    }

    @Test
    void writesCarryTheCeilingOfTheLeaseTheyWereMadeUnder() {
        when(loads.byUuid(id)).thenReturn(Optional.empty());
        manager.arrived(id, 42).join();

        manager.saveProperty(held, "CHAT_ENABLED", true);

        verify(writes).saveProperty(eq(held), eq("CHAT_ENABLED"), eq(true), eq(SessionProtocol.firstVersion(43)));
    }
}
