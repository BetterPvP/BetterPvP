package me.mykindos.betterpvp.core.settings.commands;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

@DisplayName("/settings, also /prefs, opens the settings menu")
class SettingsCommandTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        plugin = mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("is named settings with the alias prefs, and opens the one-row settings menu")
    void opensMenu() {
        final PlayerMock player = server.addPlayer();
        final String uuid = player.getUniqueId().toString();
        final SettingsCommand command = new SettingsCommand(mock(ClientManager.class));

        command.execute(player, new Client(1, new Gamer(1, uuid), uuid, player.getName(), Rank.PLAYER));

        assertEquals("settings", command.getName());
        assertEquals(List.of("prefs"), command.getAliases());
        assertEquals(9, MenuWindows.shown(player).getSize());
    }
}
