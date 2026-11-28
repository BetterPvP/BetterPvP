package me.mykindos.betterpvp.sessions;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerWhereaboutsTest {

    @Test
    void survivesTheWire() {
        final List<PlayerWhereabouts> players = List.of(
                new PlayerWhereabouts(UUID.randomUUID(), "Steve", "proxy-abc", "hub-xyz"),
                new PlayerWhereabouts(UUID.randomUUID(), "Alex_2", "proxy-def", null));
        assertEquals(players, PlayerWhereabouts.decode(PlayerWhereabouts.encode(players)));
    }

    @Test
    void nobodyOnlineIsAnEmptyList() {
        assertTrue(PlayerWhereabouts.decode(PlayerWhereabouts.encode(List.of())).isEmpty());
    }
}
