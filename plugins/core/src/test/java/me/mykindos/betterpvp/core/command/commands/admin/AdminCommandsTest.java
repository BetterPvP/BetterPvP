package me.mykindos.betterpvp.core.command.commands.admin;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineHuman;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.command.CommandSender;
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
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Staff commands: freezing a player, kicking one with a reason, vanishing, and broadcasting through the chat filter.
 */
class AdminCommandsTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private final Map<UUID, Client> clients = new HashMap<>();
    private final ClientManager clientManager = mock(ClientManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private PlayerMock admin;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        when(clientManager.search()).thenAnswer(invocation -> new SearchEngineBase<>(this::byId, this::byId, this::byName));
        when(clientManager.search(any(CommandSender.class))).thenAnswer(invocation ->
                new SearchEngineHuman<>(invocation.getArgument(0), this::byId, this::byId, this::byName));
        admin = join("Admin", Rank.ADMIN);
        player = join("Steve", Rank.PLAYER);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Freezing a player tells them and staff, and freezing a frozen player thaws them")
    void freeze() {
        final FreezeCommand command = new FreezeCommand(clientManager, effects);

        command.execute(admin, client(admin), "Steve");
        verify(effects).addEffect(player, null, EffectTypes.FROZEN, "Freeze", 1, 1000, true, true);
        verify(clientManager).sendMessageToRank(eq("core.prefix.freeze"), any(Component.class), eq(Rank.TRIAL_MOD));
        assertEquals(List.of("core.command.freeze.frozen_target"), keys(player));

        when(effects.hasEffect(player, EffectTypes.FROZEN)).thenReturn(true);
        command.execute(admin, client(admin), "Steve");
        verify(effects).removeEffect(player, EffectTypes.FROZEN);
        assertEquals(List.of("core.command.freeze.unfrozen_target"), keys(player));

        command.execute(admin, client(admin));
        command.execute(admin, client(admin), "Nobody");
        assertEquals(List.of("core.command.freeze.usage", "core.command.freeze.target_not_found"), keys(admin));
    }

    @Test
    @DisplayName("Kicking needs a player and a reason, kicks them with it, and tells the server")
    void kick() {
        final KickCommand command = new KickCommand(clientManager);

        command.execute(admin, client(admin), "Steve");
        assertTrue(player.isOnline());
        assertEquals(List.of("core.command.kick.usage"), keys(admin));

        command.execute(admin, client(admin), "Steve", "spamming", "chat");
        assertFalse(player.isOnline());
        assertTrue(keys(admin).contains("core.command.kick.broadcast"));
    }

    @Test
    @DisplayName("Vanishing hides the admin and tells everyone they left, and vanishing again brings them back")
    void vanish() {
        final AdminVanishCommand command = new AdminVanishCommand(effects, clientManager);

        command.execute(admin, client(admin));
        verify(effects).addEffect(eq(admin), eq(admin), eq(EffectTypes.VANISH), any(), eq(1), eq(100L), eq(true),
                eq(true), eq(false), isNull());
        assertTrue(keys(player).contains("core.command.vanish.fake_leave"));

        command.execute(admin, client(admin));
        verify(effects).removeEffect(eq(admin), eq(EffectTypes.VANISH), any(String.class));
        assertTrue(keys(player).contains("core.command.vanish.fake_join"));
    }

    @Test
    @DisplayName("A broadcast needs a message, and goes to every player once the chat filter has checked it")
    void broadcast() {
        final IFilterService filter = mock(IFilterService.class);
        when(filter.filterMessage(any(Component.class))).thenAnswer(invocation ->
                CompletableFuture.completedFuture(invocation.getArgument(0)));
        final BroadcastCommand command = new BroadcastCommand(clientManager, filter);

        command.execute(admin, client(admin));
        assertEquals(List.of("core.command.broadcast.message_required"), keys(admin));
        verify(filter, never()).filterMessage(any(Component.class));

        command.execute(admin, client(admin), "Restart", "soon");
        eventually(() -> assertTrue(keys(player).contains("core.command.broadcast.player_message")));

        command.execute(server.getConsoleSender(), new String[]{"Maintenance"});
        eventually(() -> assertTrue(keys(player).contains("core.command.broadcast.server_message")));
    }

    @Test
    @DisplayName("Custom effect give checks player, effect and numbers, then applies it in seconds and tells staff")
    void customEffectGive() {
        final CustomEffectCommand.CustomEffectGiveSubCommand give =
                new CustomEffectCommand.CustomEffectGiveSubCommand(effects, clientManager);
        final String noJump = EffectTypes.NO_JUMP.getName().replace(' ', '_');

        give.execute(admin, client(admin), "Steve");
        give.execute(admin, client(admin), "Nobody", noJump);
        give.execute(admin, client(admin), "Steve", "not_an_effect");
        give.execute(admin, client(admin), "Steve", noJump, "ten");
        give.execute(admin, client(admin), "Steve", noJump, "10", "x");
        assertEquals(List.of("core.command.customeffect.give.usage", "core.command.customeffect.invalid_target",
                "core.command.customeffect.invalid_effect", "core.command.customeffect.invalid_number",
                "core.command.customeffect.invalid_number"), keys(admin));

        give.execute(admin, client(admin), "Steve", noJump);
        verify(effects).addEffect(player, EffectTypes.NO_JUMP, 1, 30_000L);
        give.execute(admin, client(admin), "Steve", noJump, "10", "3");
        verify(effects).addEffect(player, EffectTypes.NO_JUMP, 3, 10_000L);
        verify(clientManager, Mockito.times(2)).sendMessageToRank(eq("core.prefix.effect"), any(Component.class), eq(Rank.TRIAL_MOD));
        assertEquals("PLAYER", give.getArgumentType(1));
        assertEquals("EFFECT", give.getArgumentType(2));
    }

    @Test
    @DisplayName("Custom effect clear removes every effect, or the one named, and the bare command shows usage")
    void customEffectClear() {
        final CustomEffectCommand.CustomEffectClearSubCommand clear =
                new CustomEffectCommand.CustomEffectClearSubCommand(effects, clientManager);
        final CustomEffectCommand command = new CustomEffectCommand(
                new CustomEffectCommand.CustomEffectGiveSubCommand(effects, clientManager), clear);

        command.execute(admin, client(admin));
        clear.execute(admin, client(admin));
        clear.execute(admin, client(admin), "Nobody");
        clear.execute(admin, client(admin), "Steve", "not_an_effect");
        assertEquals(List.of("core.command.customeffect.usage", "core.command.customeffect.clear.usage",
                "core.command.customeffect.invalid_target", "core.command.customeffect.invalid_effect"), keys(admin));

        clear.execute(admin, client(admin), "Steve");
        verify(effects).removeAllEffects(player);
        clear.execute(admin, client(admin), "Steve", EffectTypes.FROZEN.getName());
        verify(effects).removeEffect(player, EffectTypes.FROZEN);
        assertEquals("SUBCOMMAND", command.getArgumentType(1));
        assertEquals(2, command.getSubCommands().size());
    }

    private Optional<Client> byId(UUID id) {
        return Optional.ofNullable(id == null ? null : clients.get(id));
    }

    private Optional<Client> byName(String name) {
        return clients.values().stream().filter(client -> client.getName().equalsIgnoreCase(name)).findFirst();
    }

    private PlayerMock join(String name, Rank rank) {
        final PlayerMock joined = server.addPlayer(name);
        final String id = joined.getUniqueId().toString();
        clients.put(joined.getUniqueId(), new Client(1, new Gamer(1, id), id, name, rank));
        return joined;
    }

    private Client client(PlayerMock player) {
        return clients.get(player.getUniqueId());
    }

    /** Broadcasts are sent off the main thread, so their result is waited for, up to five seconds. */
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
