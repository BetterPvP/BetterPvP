package me.mykindos.betterpvp.core.client.network;

import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.RecordingMessageBus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Player change notes")
class PlayerChangesTest {

    private final RecordingMessageBus bus = new RecordingMessageBus();
    private final PlayerChanges changes = new PlayerChanges(() -> bus, () -> "camp-1");
    private final List<String> heard = new ArrayList<>();

    @Test
    @DisplayName("name the player and what changed, and nothing else")
    void announceNamesPlayerAndChange() {
        final UUID player = UUID.randomUUID();
        changes.announce(player, PlayerChange.RANK);

        assertEquals(1, bus.published.size());
        final BusMessage note = bus.published.getFirst();
        assertEquals(PlayerChanges.TOPIC, note.getTopic());
        assertEquals(Map.of("player", player.toString(), "what", "RANK"), note.getPayload());
    }

    @Test
    @DisplayName("are not sent while the bus cannot send")
    void nothingSentWhenUnavailable() {
        bus.available = false;
        changes.announce(UUID.randomUUID(), PlayerChange.PUNISHMENTS);
        assertTrue(bus.published.isEmpty());
    }

    @Test
    @DisplayName("from another server reach the handler")
    void othersAreHeard() {
        changes.listen((player, change) -> heard.add(player + " " + change));
        final UUID player = UUID.randomUUID();

        bus.arrive(note("camp-2", player.toString(), "PROPERTIES"));

        assertEquals(List.of(player + " PROPERTIES"), heard);
    }

    @Test
    @DisplayName("from this server, or that cannot be read, are ignored")
    void ownAndMalformedAreIgnored() {
        changes.listen((player, change) -> heard.add(player + " " + change));

        bus.arrive(note("camp-1", UUID.randomUUID().toString(), "RANK"));
        bus.arrive(note("camp-2", "not-a-uuid", "RANK"));
        bus.arrive(note("camp-2", UUID.randomUUID().toString(), "SHOES"));

        assertTrue(heard.isEmpty());
    }

    private static BusMessage note(String origin, String player, String what) {
        return BusMessage.builder().topic(PlayerChanges.TOPIC).origin(origin)
                .payload(Map.of("player", player, "what", what)).build();
    }
}
