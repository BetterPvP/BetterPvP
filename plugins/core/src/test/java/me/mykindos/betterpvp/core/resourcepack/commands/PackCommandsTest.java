package me.mykindos.betterpvp.core.resourcepack.commands;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackListener;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The resource pack commands")
class PackCommandsTest {

    private ServerMock server;
    private PlayerMock admin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        admin = server.addPlayer("Admin");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("reloading packs reloads the release and names the channel")
    void reload() {
        final ResourcePackService service = mock(ResourcePackService.class);
        when(service.getChannel()).thenReturn("staging");

        new ReloadPacksCommand(service).execute(admin, mock(Client.class));

        verify(service).reload();
        assertNotNull(admin.nextMessage());
    }

    @Test
    @DisplayName("resending packs goes to the admin, or the player named, and not to someone offline")
    void resend() {
        final ResourcePackListener sender = mock(ResourcePackListener.class);
        final PlayerMock steve = server.addPlayer("Steve");
        final ResendPacksCommand resend = new ResendPacksCommand(sender);

        resend.execute(admin, mock(Client.class));
        resend.execute(admin, mock(Client.class), "Steve");
        verify(sender).resend(admin);
        verify(sender).resend(steve);

        resend.execute(admin, mock(Client.class), "Nobody");
        verify(sender, times(2)).resend(any());
    }
}
