package me.mykindos.betterpvp.core.utilities.model;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.sound.AudioExperience;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Takes of one sound")
class SoundTakesTest {

    private final SoundTakes takes = new SoundTakes("npc.test", 3, 0.5f);
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("never repeat back to back for a player, also when another player hears them in between, and all get used")
    void neverRepeats() {
        final PlayerMock first = server.addPlayer();
        final PlayerMock second = server.addPlayer();
        for (int i = 0; i < 100; i++) {
            takes.play(first);
            takes.play(second, second.getLocation());
        }

        for (PlayerMock player : List.of(first, second)) {
            final List<String> heard = player.getHeardSounds().stream().map(AudioExperience::getSound).toList();
            for (int i = 1; i < heard.size(); i++) {
                assertNotEquals(heard.get(i - 1), heard.get(i));
            }
            assertEquals(Set.of("betterpvp:npc.test.1", "betterpvp:npc.test.2", "betterpvp:npc.test.3"), new HashSet<>(heard));
        }
    }

    @Test
    @DisplayName("need more than one recording")
    void needsTwo() {
        assertThrows(IllegalArgumentException.class, () -> new SoundTakes("npc.test", 1, 1f));
    }
}
