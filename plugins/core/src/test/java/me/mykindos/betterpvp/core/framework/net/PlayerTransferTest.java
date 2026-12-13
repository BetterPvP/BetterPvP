package me.mykindos.betterpvp.core.framework.net;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DisplayName("Sending several players at once")
class PlayerTransferTest {

    private final Player first = mock(Player.class);
    private final Player second = mock(Player.class);

    @Test
    @DisplayName("a party is only sent when every one of them was")
    void onePlayerNotSentMeansThePartyWasNot() {
        assertFalse(refusing(Set.of(second)).transferAll(List.of(first, second), "camp-2").join());
    }

    @Test
    @DisplayName("nobody sent at all is not a party sent")
    void nobodySentIsNotSent() {
        assertFalse(refusing(Set.of(first, second)).transferAll(List.of(first, second), "camp-2").join());
    }

    @Test
    @DisplayName("everybody sent is a party sent")
    void everybodySentIsSent() {
        assertTrue(refusing(Set.of()).transferAll(List.of(first, second), "camp-2").join());
    }

    @Test
    @DisplayName("sending each answers with exactly those who were not sent")
    void sendingEachNamesThoseLeftBehind() {
        assertEquals(List.of(second), refusing(Set.of(second)).transferEach(List.of(first, second), "camp-2").join());
        assertEquals(List.of(), refusing(Set.of()).transferEach(List.of(first, second), "camp-2").join());
    }

    private static PlayerTransfer refusing(Set<Player> refused) {
        return new PlayerTransfer() {
            @Override
            public @NotNull CompletableFuture<Boolean> transfer(@NotNull Player traveller, @NotNull String server) {
                return CompletableFuture.completedFuture(!refused.contains(traveller));
            }

            @Override
            public boolean isAvailable() {
                return true;
            }
        };
    }
}
