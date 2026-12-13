package me.mykindos.betterpvp.core.command;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.listener.CommandListener;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * How typed commands reach their command: rank and enabled checks for players, console-only commands from the
 * console, sub-commands and their arguments, and which commands a player's client is told about.
 */
class CommandDispatchTest {

    private ServerMock server;
    private final Map<UUID, Client> clients = new HashMap<>();
    private CommandManager commands;
    private CommandListener listener;
    private Recording clan;
    private Recording invite;
    private ConsoleRecording broadcast;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final ClientManager manager = mock(ClientManager.class);
        when(manager.search()).thenReturn(new SearchEngineBase<>(id -> Optional.ofNullable(clients.get(id)),
                id -> Optional.empty(), name -> Optional.empty()));
        commands = new CommandManager();
        listener = new ConstructorGraph(Map.of(ClientManager.class, manager, CommandManager.class, commands))
                .get(CommandListener.class);

        clan = command(new Recording("clan"), Rank.PLAYER);
        invite = command(new Recording("invite"), Rank.MODERATOR);
        clan.getSubCommands().add(invite);
        command(new Recording("ban"), Rank.ADMIN);
        broadcast = command(new ConsoleRecording("broadcast"), Rank.ADMIN);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A player's command runs with its arguments, and the typed line goes no further")
    void aCommandRuns() {
        final PlayerMock player = join("Steve", Rank.PLAYER);

        final PlayerCommandPreprocessEvent event = type(player, "/clan info Wolves");

        assertTrue(event.isCancelled());
        assertEquals(List.of("info", "Wolves"), clan.ran);
    }

    @Test
    @DisplayName("A sub-command runs with its own arguments when the player has its rank")
    void aSubCommandRuns() {
        final PlayerMock moderator = join("Mod", Rank.MODERATOR);

        type(moderator, "/clan invite Alex");

        assertEquals(List.of("Alex"), invite.ran);
        assertTrue(clan.ran.isEmpty());
    }

    @Test
    @DisplayName("A player without the rank is told so, and an op runs it anyway")
    void rankIsChecked() {
        final PlayerMock player = join("Steve", Rank.PLAYER);

        final PlayerCommandPreprocessEvent denied = type(player, "/clan invite Alex");

        assertFalse(denied.isCancelled());
        assertTrue(invite.ran.isEmpty());
        assertEquals("core.command.generic.insufficient_privileges", key(player.nextComponentMessage()));

        player.setOp(true);
        type(player, "/clan invite Alex");
        assertEquals(List.of("Alex"), invite.ran);
    }

    @Test
    @DisplayName("A disabled command doesn't run, and an unknown one is swallowed unless the player is an admin")
    void disabledAndUnknown() {
        final PlayerMock player = join("Steve", Rank.PLAYER);
        final PlayerMock admin = join("Admin", Rank.ADMIN);
        clan.setEnabled(false);

        final PlayerCommandPreprocessEvent disabled = type(player, "/clan");
        final PlayerCommandPreprocessEvent unknown = type(player, "/plugins");
        final PlayerCommandPreprocessEvent adminUnknown = type(admin, "/plugins");

        assertTrue(clan.ran.isEmpty());
        assertFalse(disabled.isCancelled());
        assertTrue(unknown.isCancelled());
        assertFalse(adminUnknown.isCancelled());
    }

    @Test
    @DisplayName("The console runs only console commands, and not when they are disabled")
    void consoleCommands() {
        final CommandSender console = server.getConsoleSender();

        final ServerCommandEvent ran = new ServerCommandEvent(console, "broadcast Restart soon");
        listener.onServerCommand(ran);
        final ServerCommandEvent playerOnly = new ServerCommandEvent(console, "clan info");
        listener.onServerCommand(playerOnly);
        broadcast.setEnabled(false);
        final ServerCommandEvent disabled = new ServerCommandEvent(console, "broadcast again");
        listener.onServerCommand(disabled);

        assertTrue(ran.isCancelled());
        assertEquals(List.of(List.of("Restart", "soon")), broadcast.fromConsole);
        assertFalse(playerOnly.isCancelled());
        assertTrue(clan.ran.isEmpty());
        assertFalse(disabled.isCancelled());
    }

    @Test
    @DisplayName("A player is only told about commands their rank can use, and namespaced duplicates are dropped")
    void theCommandListFollowsRank() {
        final PlayerMock player = join("Steve", Rank.PLAYER);
        final List<String> sent = new ArrayList<>(List.of("clan", "ban", "plugins", "minecraft:minecraft", "bpvp:clan"));

        listener.onCommandListSent(new PlayerCommandSendEvent(player, sent));

        assertEquals(List.of("clan"), sent);

        final PlayerMock admin = join("Admin", Rank.ADMIN);
        final List<String> all = new ArrayList<>(List.of("clan", "ban", "plugins", "minecraft:minecraft"));
        listener.onCommandListSent(new PlayerCommandSendEvent(admin, all));
        assertEquals(List.of("clan", "ban", "plugins"), all);
    }

    @Test
    @DisplayName("Tab completion lists sub-commands and their aliases, and a wrapper completes a sub-command's own arguments")
    void tabCompletion() {
        invite.getAliases().add("inv");

        assertEquals(List.of("invite", "inv"), clan.processTabComplete(server.getConsoleSender(), new String[]{"in"}));
        assertNull(key(Component.empty()));
        final SpigotCommandWrapper wrapper = new SpigotCommandWrapper(mock(ClientManager.class), clan, "clan",
                "", "", List.of());
        assertEquals(List.of(), wrapper.tabComplete(server.getConsoleSender(), "clan", new String[]{}, null));
        assertEquals(List.of("invite", "inv"), wrapper.tabComplete(server.getConsoleSender(), "clan", new String[]{"i"}, null));
        assertTrue(wrapper.execute(server.getConsoleSender(), "clan", new String[]{}));
    }

    private <T extends Command> T command(T command, Rank rank) {
        command.setEnabled(true);
        command.setRequiredRank(rank);
        commands.addObject(command.getName(), command);
        return command;
    }

    private PlayerMock join(String name, Rank rank) {
        final PlayerMock player = server.addPlayer(name);
        final String id = player.getUniqueId().toString();
        clients.put(player.getUniqueId(), new Client(1, new Gamer(1, id), id, name, rank));
        return player;
    }

    private PlayerCommandPreprocessEvent type(Player player, String line) {
        final PlayerCommandPreprocessEvent event = new PlayerCommandPreprocessEvent(player, line);
        listener.onPlayerCommandPreProcess(event);
        return event;
    }

    private static String key(Component component) {
        if (component == null) {
            return null;
        }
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

    static class Recording extends Command {

        private final String name;
        final List<String> ran = new ArrayList<>();

        Recording(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getDescription() {
            return "core.test.description";
        }

        @Override
        public void execute(Player player, Client client, String... args) {
            ran.addAll(List.of(args));
        }
    }

    static class ConsoleRecording extends Recording implements IConsoleCommand {

        final List<List<String>> fromConsole = new ArrayList<>();

        ConsoleRecording(String name) {
            super(name);
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            fromConsole.add(List.of(args));
        }
    }
}
