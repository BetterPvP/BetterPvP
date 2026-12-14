package me.mykindos.betterpvp.core.client.commands;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineHuman;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@code /client}: staff toggle admin mode, look a player up with their past names and playtime, move a player's rank
 * up or down, count every client and set a creator's media channel.
 */
class ClientCommandTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private ClientManager clients;
    private ClientSQLLayer sql;
    private SearchEngineHuman<Client> search;
    private ClientCommand command;
    private PlayerMock staff;
    private Client staffClient;
    private Client target;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        final Core core = mock(Core.class);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        clients = mock(ClientManager.class);
        sql = mock(ClientSQLLayer.class);
        when(clients.getSqlLayer()).thenReturn(sql);
        search = mock(SearchEngineHuman.class);
        when(clients.search(any())).thenReturn(search);
        when(search.offline(anyString())).thenReturn(inline(Optional.empty()));
        command = new ConstructorGraph(Map.of(Core.class, core, ClientManager.class, clients)).get(ClientCommand.class);

        staff = server.addPlayer("Staff");
        staffClient = client("Staff", staff.getUniqueId(), Rank.ADMIN);
        target = client("Target", UUID.randomUUID(), Rank.HELPER);
        when(search.offline("Target")).thenReturn(inline(Optional.of(target)));
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("It has six sub-commands, and on its own asks for one")
    void itNeedsASubCommand() {
        assertEquals(List.of("admin", "search", "promote", "demote", "count", "setmediachannel"),
                command.getSubCommands().stream().map(ICommand::getName).toList());
        assertEquals("client", command.getName());
        command.execute(staff, staffClient);
        assertEquals(List.of("core.command.client.subcommand.required"), keys(staff));
        assertEquals(Rank.ADMIN, sub("admin").getRequiredRank());
        assertEquals(Rank.ADMIN, sub("search").getRequiredRank());
        assertEquals("PLAYER", sub("promote").getArgumentType(1));
        assertEquals("NONE", sub("setmediachannel").getArgumentType(2));
    }

    @Test
    @DisplayName("Admin mode toggles each time and is announced to staff")
    void adminModeToggles() {
        sub("admin").execute(staff, staffClient);
        assertTrue(staffClient.isAdministrating());
        sub("admin").execute(staff, staffClient);
        assertFalse(staffClient.isAdministrating());
        assertEquals(List.of("core.command.client.admin.status", "core.command.client.admin.status"), keys(staff));
        verify(clients, Mockito.times(2)).sendMessageToRank(eq("core.prefix.core"), any(Component.class), eq(Rank.TRIAL_MOD));
    }

    @Test
    @DisplayName("Searching shows the name, past names and playtime, or says nobody was found")
    void searchShowsAPlayer() {
        when(sql.getPreviousNames(target)).thenReturn(List.of("OldName"));
        // The search fires an async event, so it has to answer off the main thread like the real lookup
        when(search.offline("Target")).thenReturn(CompletableFuture.completedFuture(Optional.of(target)));
        when(search.offline("Nobody")).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        sub("search").execute(staff, staffClient);
        sub("search").execute(staff, staffClient, "Target");
        final List<String> seen = awaitKeys(staff, "core.command.client.search.playtime_season");
        assertTrue(seen.contains("core.command.client.search.name_required"), seen.toString());
        assertTrue(seen.contains("core.command.client.search.header"), seen.toString());
        assertTrue(seen.contains("core.command.client.search.previous_names"), seen.toString());
        assertTrue(seen.contains("core.command.client.search.playtime_total"), seen.toString());

        sub("search").execute(staff, staffClient, "Nobody");
        awaitKeys(staff, "core.command.client.search.not_found");
    }

    @Test
    @DisplayName("An operator moves a rank up and down, and saves it, but not past the top or bottom")
    void operatorsPromoteAndDemote() {
        staff.setOp(true);
        sub("promote").execute(staff, staffClient);
        assertEquals(List.of("core.command.client.target.required"), keys(staff));

        sub("promote").execute(staff, staffClient, "Target");
        awaitKeys(staff, "core.command.client.promote.success");
        assertEquals(Rank.TRIAL_MOD, target.getRank());
        assertEquals(Rank.ShowTag.SHORT.name(), target.getProperty(ClientProperty.SHOW_TAG).orElseThrow());
        verify(clients).save(target);

        target.setRank(Rank.MODERATOR);
        sub("promote").execute(staff, staffClient, "Target");
        awaitKeys(staff, "core.command.client.promote.success");
        assertEquals(Rank.ADMIN, target.getRank());
        assertEquals(Rank.ShowTag.NONE.name(), target.getProperty(ClientProperty.SHOW_TAG).orElseThrow());

        target.setRank(Rank.DEVELOPER);
        sub("promote").execute(staff, staffClient, "Target");
        awaitKeys(staff, "core.command.client.promote.highest");

        target.setRank(Rank.YOUTUBE);
        sub("demote").execute(staff, staffClient, "Target");
        awaitKeys(staff, "core.command.client.demote.success");
        assertEquals(Rank.PLAYER, target.getRank());
        sub("demote").execute(staff, staffClient, "Target");
        awaitKeys(staff, "core.command.client.demote.lowest");
        sub("demote").execute(staff, staffClient);
        sub("demote").execute(staff, staffClient, "Nobody");
        assertTrue(keys(staff).contains("core.command.client.target.required"));
    }

    @Test
    @DisplayName("A non-operator admin can move ranks below their own, but not grant their own rank or above")
    void adminsMoveRanksBelowTheirOwn() {
        sub("promote").execute(staff, staffClient, "Target");
        awaitKeys(staff, "core.command.client.promote.success");
        assertEquals(Rank.TRIAL_MOD, target.getRank());

        sub("demote").execute(staff, staffClient, "Target");
        awaitKeys(staff, "core.command.client.demote.success");
        assertEquals(Rank.HELPER, target.getRank());
    }

    @Test
    @DisplayName("A non-operator admin can't make someone an admin, nor demote someone of their own rank")
    void adminsAreRefusedAtOrAboveTheirRank() {
        target.setRank(Rank.MODERATOR);
        sub("promote").execute(staff, staffClient, "Target");
        awaitKeys(staff, "core.command.client.promote.not_allowed");
        assertEquals(Rank.MODERATOR, target.getRank());

        target.setRank(Rank.ADMIN);
        sub("demote").execute(staff, staffClient, "Target");
        awaitKeys(staff, "core.command.client.demote.not_allowed");
        assertEquals(Rank.ADMIN, target.getRank());
        verify(clients, never()).save(target);
    }

    @Test
    @DisplayName("The protected account can only be demoted by itself")
    void theProtectedAccountIsLeftAlone() {
        staff.setOp(true);
        final Client owner = client("Owner", UUID.fromString("e1f5d06b-685b-46a0-b22c-176d6aefffff"), Rank.DEVELOPER);
        when(search.offline("Owner")).thenReturn(inline(Optional.of(owner)));

        sub("demote").execute(staff, staffClient, "Owner");
        sub("demote").execute(staff, owner, "Owner");

        awaitKeys(staff, "core.command.client.demote.success");
        assertEquals(Rank.ADMIN, owner.getRank(), "demoted once, by itself");
    }

    @Test
    @DisplayName("Count reports every client, and the media channel is saved or cleared")
    void countAndMediaChannel() {
        when(sql.getTotalClients()).thenReturn(1234);
        sub("count").execute(staff, staffClient);
        assertEquals(List.of("core.command.client.count"), keys(staff));

        sub("setmediachannel").execute(staff, staffClient);
        assertEquals(List.of("core.command.client.target.required"), keys(staff));
        sub("setmediachannel").execute(staff, staffClient, "Target", "youtube.com/@target");
        awaitCondition(() -> "youtube.com/@target".equals(target.getProperty(ClientProperty.MEDIA_CHANNEL).orElse(null)));
        sub("setmediachannel").execute(staff, staffClient, "Target");
        awaitCondition(() -> "".equals(target.getProperty(ClientProperty.MEDIA_CHANNEL).orElse(null)));
    }

    /**
     * A finished lookup whose async steps run on the calling thread, where the test's stub of Core's plugin lookup
     * holds; the commands' own lookups answer on another thread.
     */
    private static <T> CompletableFuture<T> inline(T value) {
        final CompletableFuture<T> future = new CompletableFuture<>() {
            @Override
            public Executor defaultExecutor() {
                return Runnable::run;
            }

            @Override
            public <U> CompletableFuture<U> newIncompleteFuture() {
                return new CompletableFuture<>();
            }
        };
        future.complete(value);
        return future;
    }

    private ICommand sub(String name) {
        return command.getSubCommand(name).orElseThrow();
    }

    private static Client client(String name, UUID uuid, Rank rank) {
        return new Client(name.hashCode(), new Gamer(name.hashCode(), uuid.toString()), uuid.toString(), name, rank);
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

    private static List<String> awaitKeys(PlayerMock player, String key) {
        final List<String> seen = new ArrayList<>();
        awaitCondition(() -> {
            seen.addAll(keys(player));
            return seen.contains(key);
        });
        return seen;
    }

    private static void awaitCondition(BooleanSupplier condition) {
        final long deadline = System.currentTimeMillis() + 10_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("Timed out");
            }
            Thread.onSpinWait();
        }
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
