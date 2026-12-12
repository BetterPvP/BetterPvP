package me.mykindos.betterpvp.core.client.gamer.commands;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@code /setprotection}: sets how many minutes of PvP protection a player has left, renews the effect when they're
 * online, and tells staff.
 */
class SetProtectionCommandTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private PlayerMock staff;
    private Client staffClient;
    private final EffectManager effects = mock(EffectManager.class);
    private final ClientManager clients = mock(ClientManager.class);
    private final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
    private SetProtectionCommand command;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // Saving a gamer property announces the change through the core plugin
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        staff = server.addPlayer("Staff");
        staffClient = client(staff.getUniqueId(), "Staff");
        when(clients.search()).thenReturn(search);
        when(search.offline("Nobody")).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        command = new SetProtectionCommand(effects, clients);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("It needs a player and a duration, a player that exists, and a duration that isn't negative")
    void checksItsArguments() {
        command.execute(staff, staffClient, "Alex");
        assertEquals("core.command.setprotection.usage", key(staff.nextComponentMessage()));
        command.execute(staff, staffClient, "Nobody", "5");
        assertEquals("core.command.protection.invalid_player", key(staff.nextComponentMessage()));

        final Client alex = offline("Alex");
        command.execute(staff, staffClient, "Alex", "soon");
        assertEquals("core.command.setprotection.invalid_duration", key(staff.nextComponentMessage()));
        command.execute(staff, staffClient, "Alex", "-1");
        assertEquals("core.command.setprotection.invalid_duration", key(staff.nextComponentMessage()));

        assertTrue(alex.getGamer().getProperty(GamerProperty.REMAINING_PVP_PROTECTION).isEmpty());
        assertEquals("setprotection", command.getName());
        assertEquals("setprotection <player> <duration>", command.getUsage());
        assertEquals("PLAYER", command.getArgumentType(1));
        assertEquals("NONE", command.getArgumentType(2));
    }

    @Test
    @DisplayName("An offline player's protection is saved in milliseconds and staff are told")
    void offlinePlayer() {
        final Client alex = offline("Alex");

        command.execute(staff, staffClient, "Alex", "1.5");

        assertEquals(Optional.of(90_000L), alex.getGamer().getProperty(GamerProperty.REMAINING_PVP_PROTECTION));
        verify(effects, never()).addEffect(any(), eq(EffectTypes.PROTECTION), any(Long.class));
        verify(clients).sendMessageToRank(eq("core.prefix.protection"), any(), eq(Rank.TRIAL_MOD));
        assertNull(staff.nextComponentMessage());
    }

    @Test
    @DisplayName("An online player has their protection effect renewed and is told how long they have")
    void onlinePlayer() {
        final PlayerMock alex = server.addPlayer("Alex");
        when(search.offline("Alex")).thenReturn(CompletableFuture.completedFuture(
                Optional.of(client(alex.getUniqueId(), "Alex"))));

        command.execute(staff, staffClient, "Alex", "10");

        verify(effects).removeEffect(alex, EffectTypes.PROTECTION);
        verify(effects).addEffect(alex, EffectTypes.PROTECTION, 600_000L);
        assertEquals("core.command.setprotection.target_set", key(alex.nextComponentMessage()));
    }

    private Client offline(String name) {
        final Client client = client(UUID.randomUUID(), name);
        when(search.offline(name)).thenReturn(CompletableFuture.completedFuture(Optional.of(client)));
        return client;
    }

    private static Client client(UUID id, String name) {
        return new Client(1, new Gamer(1, id.toString()), id.toString(), name, Rank.PLAYER);
    }

    private static String key(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = key(child);
            if (key != null) {
                return key;
            }
        }
        return null;
    }
}
