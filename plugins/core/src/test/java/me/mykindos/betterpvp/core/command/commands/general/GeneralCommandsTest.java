package me.mykindos.betterpvp.core.command.commands.general;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.events.kill.PlayerSuicideEvent;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Commands any player uses: killing themselves (or, for admins, someone else), ignoring a player and listing their
 * own effects.
 */
class GeneralCommandsTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private final Map<UUID, Client> clients = new HashMap<>();
    private final ClientManager clientManager = mock(ClientManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final List<PlayerSuicideEvent> suicides = new ArrayList<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        when(clientManager.search()).thenReturn(new SearchEngineBase<>(id -> Optional.ofNullable(clients.get(id)),
                id -> Optional.ofNullable(clients.get(id)),
                name -> clients.values().stream().filter(c -> c.getName().equalsIgnoreCase(name)).findFirst()));
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onSuicide(PlayerSuicideEvent event) {
                suicides.add(event);
            }
        }, MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Killing yourself starts the suicide countdown, unless you are frozen")
    void killSelf() {
        final KillCommand command = new KillCommand(effects);
        final PlayerMock player = join("Steve", Rank.PLAYER);

        command.execute(player, client(player));
        assertEquals(1, suicides.size());
        assertEquals("Suicide", suicides.getFirst().getTitleText());

        when(effects.hasEffect(player, EffectTypes.FROZEN)).thenReturn(true);
        command.execute(player, client(player));
        assertEquals(1, suicides.size());
        assertEquals(List.of("core.command.kill.self.blocked"), keys(player));
    }

    @Test
    @DisplayName("An admin kills a named player, a wrong argument count shows usage, and a player can't kill others")
    void killOthers() {
        final KillCommand command = new KillCommand(effects);
        final PlayerMock admin = join("Admin", Rank.ADMIN);
        final PlayerMock player = join("Steve", Rank.PLAYER);
        final PlayerMock target = join("Alex", Rank.PLAYER);

        command.execute(player, client(player), "Alex");
        assertTrue(target.getHealth() > 0);

        command.execute(admin, client(admin), "Alex", "now");
        command.execute(admin, client(admin), "Alex");

        assertEquals(0.0, target.getHealth());
        assertEquals(List.of("core.command.kill.other.usage", "core.command.kill.other.success"), keys(admin));
    }

    @Test
    @DisplayName("Ignoring a player saves it, doing it again removes it, and an unknown name is reported")
    void ignore() {
        final IgnoreCommand command = new IgnoreCommand(clientManager);
        final PlayerMock player = join("Steve", Rank.PLAYER);
        final PlayerMock other = join("Alex", Rank.PLAYER);

        command.execute(player, client(player));
        assertEquals(List.of("core.command.ignore.usage"), keys(player));

        command.execute(player, client(player), "Alex");
        eventually(() -> verify(clientManager).saveIgnore(client(player), client(other)));
        eventually(() -> assertEquals(List.of("core.command.ignore.add.success"), keys(player)));

        client(player).getIgnores().add(other.getUniqueId());
        command.execute(player, client(player), "Alex");
        eventually(() -> verify(clientManager).removeIgnore(client(player), client(other)));

        command.execute(player, client(player), "Nobody");
        final List<String> seen = new ArrayList<>();
        eventually(() -> {
            seen.addAll(keys(player));
            assertTrue(seen.contains("core.command.ignore.player_not_found"), seen.toString());
        });
    }

    @Test
    @DisplayName("Show effects says there are none when the player has no effects")
    void showEffectsWithNone() {
        final ShowEffectsCommand command = new ShowEffectsCommand(effects);
        final PlayerMock player = join("Steve", Rank.PLAYER);
        when(effects.getObject(player.getUniqueId().toString())).thenReturn(Optional.empty());

        command.execute(player, client(player));

        assertEquals(List.of("core.command.showeffects.none"), keys(player));
    }

    /** The command answers off the main thread, so its result is waited for, up to five seconds. */
    private static void eventually(Runnable assertion) {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (true) {
            try {
                assertion.run();
                return;
            } catch (AssertionError | RuntimeException e) {
                if (System.currentTimeMillis() > deadline) {
                    throw e;
                }
                Thread.onSpinWait();
            }
        }
    }

    private PlayerMock join(String name, Rank rank) {
        final PlayerMock player = server.addPlayer(name);
        final String id = player.getUniqueId().toString();
        clients.put(player.getUniqueId(), new Client(1, new Gamer(1, id), id, name, rank));
        return player;
    }

    private Client client(PlayerMock player) {
        return clients.get(player.getUniqueId());
    }

    private static List<String> keys(PlayerMock player) {
        final List<String> keys = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            final String key = key(message);
            if (key != null) {
                keys.add(key);
            }
        }
        return keys;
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
