package me.mykindos.betterpvp.core.client.network;

import me.mykindos.betterpvp.core.client.punishments.Punishment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Refreshing a player on this server")
class ClientRefreshTest {

    @Test
    @DisplayName("takes stored values that differ, but keeps ones this server has not saved yet")
    void unsavedLocalValuesWin() {
        final Map<String, Object> held = Map.of("SHOW_TAG", "SHORT", "CHAT_ENABLED", true, "MEDIA_CHANNEL", "mine");
        final Map<String, Object> stored = Map.of("SHOW_TAG", "NONE", "CHAT_ENABLED", true, "MEDIA_CHANNEL", "theirs",
                "TIME_PLAYED", 10L);

        assertEquals(Map.of("SHOW_TAG", "NONE", "TIME_PLAYED", 10L),
                ClientRefresh.changed(held, stored, Set.of("MEDIA_CHANNEL")));
    }

    @Test
    @DisplayName("treats only punishments it has not seen as new")
    void onlyUnseenPunishmentsAreNew() {
        final Punishment mute = punishment(1);
        final Punishment ban = punishment(2);

        assertEquals(List.of(ban), ClientRefresh.added(List.of(mute), List.of(mute, ban)));
        assertEquals(List.of(), ClientRefresh.added(List.of(mute, ban), List.of(mute)));
    }

    private static Punishment punishment(long id) {
        return new Punishment(id, 7, UUID.randomUUID(), null, null, 0, -1, "", null);
    }
}
