package me.mykindos.betterpvp.core.world.logger.commands.subcommands;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.world.logger.WorldLogHandler;
import me.mykindos.betterpvp.core.world.logger.WorldLogSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The world log inspect and page commands")
class InspectAndPageCommandsTest {

    private final WorldLogHandler handler = mock(WorldLogHandler.class);
    private final Set<UUID> inspecting = new HashSet<>();
    private final WorldLogSession session = new WorldLogSession();
    private ServerMock server;
    private PlayerMock staff;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        staff = server.addPlayer();
        when(handler.getInspectingPlayers()).thenReturn(inspecting);
        when(handler.getSession(staff.getUniqueId())).thenReturn(session);
        session.setPages(3);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("inspect switches inspecting on, and running it again switches it off, saying so each time")
    void inspectToggles() {
        final InspectSubCommand inspect = new InspectSubCommand(handler);

        inspect.execute(staff, mock(Client.class));
        assertTrue(inspecting.contains(staff.getUniqueId()));
        inspect.execute(staff, mock(Client.class));
        assertFalse(inspecting.contains(staff.getUniqueId()));

        assertTrue(staff.nextMessage() != null);
        assertTrue(staff.nextMessage() != null);
        assertEquals("inspect", inspect.getName());
    }

    @Test
    @DisplayName("page shows a page that exists")
    void pageShows() {
        new PageSubCommand(handler).execute(staff, mock(Client.class), "2");

        assertEquals(2, session.getCurrentPage());
        verify(handler).displayResults(staff, session, 2);
    }

    @Test
    @DisplayName("a page past the last one, or one that isn't a number, is refused")
    void pageRefused() {
        final PageSubCommand page = new PageSubCommand(handler);

        page.execute(staff, mock(Client.class), "4");
        page.execute(staff, mock(Client.class), "two");

        verify(handler, never()).displayResults(any(), any(), anyInt());
        assertEquals(1, session.getCurrentPage());
        assertTrue(staff.nextMessage() != null);
        assertTrue(staff.nextMessage() != null);
    }
}
