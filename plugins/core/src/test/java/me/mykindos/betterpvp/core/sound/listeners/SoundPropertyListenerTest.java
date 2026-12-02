package me.mykindos.betterpvp.core.sound.listeners;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.properties.ClientPropertyUpdateEvent;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The sound property listener")
class SoundPropertyListenerTest {

    private PlayerMock player;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("switching a sound setting off stops those sounds, and quitting cleans the player up")
    void propertyListener() {
        final SoundManager manager = mock(SoundManager.class);
        final SoundPropertyListener listen = new SoundPropertyListener(manager);
        final Client client = mock(Client.class);
        when(client.getUniqueId()).thenReturn(player.getUniqueId());

        listen.onClientPropertyUpdate(new ClientPropertyUpdateEvent(client, ClientProperty.MUSIC_ENABLED.name(), false, true));
        listen.onClientPropertyUpdate(new ClientPropertyUpdateEvent(client, ClientProperty.AMBIENT_ENABLED.name(), false, true));
        listen.onClientPropertyUpdate(new ClientPropertyUpdateEvent(client, ClientProperty.UI_SOUNDS_ENABLED.name(), false, true));
        listen.onClientPropertyUpdate(new ClientPropertyUpdateEvent(client, ClientProperty.MUSIC_ENABLED.name(), true, false));
        listen.onClientPropertyUpdate(new ClientPropertyUpdateEvent(client, "SOMETHING_ELSE", false, true));

        verify(manager).stopSoundsForPlayer(player, SoundCategory.MUSIC);
        verify(manager).stopSoundsForPlayer(player, SoundCategory.AMBIENT);
        verify(manager).stopSoundsForPlayer(player, SoundCategory.UI);
        verify(manager, times(3)).stopSoundsForPlayer(any(), any());

        final PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(player);
        listen.onPlayerQuit(quit);
        verify(manager).cleanupPlayer(player.getUniqueId());
    }
}
