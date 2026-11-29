package me.mykindos.betterpvp.core.playerstate;

import io.nats.client.Connection;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.playerstate.session.LocalNetworkRoster;
import me.mykindos.betterpvp.core.playerstate.session.NatsNetworkRoster;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Player state wiring")
class PlayerStateModuleTest {

    private final PlayerStateModule module = new PlayerStateModule();

    @Test
    @DisplayName("a server that keeps its players local still lists the whole network when NATS is up")
    void rosterReadsTheNetworkWithoutSharedPlayers() {
        final NatsConnection nats = mock(NatsConnection.class);
        when(nats.isUsable()).thenReturn(true);
        when(nats.getConnection()).thenReturn(mock(Connection.class));
        when(nats.prefix()).thenReturn("bpvp");

        assertInstanceOf(NatsNetworkRoster.class, module.roster(nats));
    }

    @Test
    @DisplayName("without NATS the roster is this server's players")
    void rosterIsLocalWithoutNats() {
        final NatsConnection nats = mock(NatsConnection.class);
        when(nats.isUsable()).thenReturn(false);

        assertInstanceOf(LocalNetworkRoster.class, module.roster(nats));
    }
}
