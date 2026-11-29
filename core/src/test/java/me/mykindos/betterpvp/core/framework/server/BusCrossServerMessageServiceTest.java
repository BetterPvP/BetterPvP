package me.mykindos.betterpvp.core.framework.server;

import me.mykindos.betterpvp.core.framework.net.BusMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Server messages on the bus")
class BusCrossServerMessageServiceTest {

    @Test
    @DisplayName("arrive as they were sent, signed by the server that sent them")
    void roundTrip() {
        final ServerMessage sent = ServerMessage.builder()
                .channel("AdminDirectMessage")
                .message("are you there?")
                .metadata("sender", "Rey")
                .metadata("receiver", "Finn")
                .build();

        final BusMessage onTheBus = BusMessage.builder()
                .topic(BusCrossServerMessageService.TOPIC)
                .origin("clans-1")
                .payload(BusCrossServerMessageService.toBus(sent))
                .build();
        final ServerMessage received = BusCrossServerMessageService.fromBus(onTheBus);

        assertEquals("AdminDirectMessage", received.getChannel());
        assertEquals("are you there?", received.getMessage());
        assertEquals("clans-1", received.getServer());
        assertEquals(Map.of("sender", "Rey", "receiver", "Finn"), received.getMetadata());
    }
}
