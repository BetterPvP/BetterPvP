package me.mykindos.betterpvp.core.command;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginDescriptionFile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Registering a plugin's commands: each goes into Bukkit's command map and the command manager, and its enabled flag
 * and required rank come from the plugin's config.yml, which gets the defaults (enabled, ADMIN) when they are missing.
 */
class CommandLoaderTest {

    private ServerMock server;
    private BPvPPlugin plugin;
    private CommandManager commands;
    private CommandLoader loader;

    @BeforeEach
    void setUp() throws IOException {
        server = MockBukkit.mock();
        plugin = (BPvPPlugin) server.getPluginManager().loadPlugin(TestPlugin.class,
                new PluginDescriptionFile("CommandLoaderTest", "test", TestPlugin.class.getName()), new Object[0]);
        plugin.getDataFolder().mkdirs();
        Files.writeString(new File(plugin.getDataFolder(), "config.yml").toPath(), "");
        commands = new CommandManager();
        loader = new CommandLoader(plugin, commands, mock(ClientManager.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A loaded command is in Bukkit's command map and the command manager, under its lower-cased name")
    void aCommandIsRegisteredEverywhere() {
        final TestCommand command = new TestCommand("Heal");
        command.getAliases().add("h");

        loader.load(command);

        assertSame(command, commands.getObject("heal").orElseThrow());
        assertInstanceOf(SpigotCommandWrapper.class, Bukkit.getCommandMap().getCommand("Heal"));
        assertTrue(Bukkit.getCommandMap().getCommand("Heal").getAliases().contains("h"));
        assertEquals(1, plugin.getRegisteredCommands());
    }

    @Test
    @DisplayName("A command with no settings is enabled for admins, and those defaults are written into config.yml")
    void missingSettingsGetTheDefaults() {
        final TestCommand command = new TestCommand("Heal");

        loader.load(command);

        assertTrue(command.isEnabled());
        assertEquals(Rank.ADMIN, command.getRequiredRank());
        assertTrue(config().getBoolean("command.heal.enabled"));
        assertEquals("ADMIN", config().getString("command.heal.requiredRank"));
    }

    @Test
    @DisplayName("A command's settings in config.yml decide whether it is on and who may use it, in any case")
    void settingsComeFromTheConfig() {
        config().set("command.heal.enabled", false);
        config().set("command.heal.requiredRank", "helper");
        final TestCommand command = new TestCommand("Heal");

        loader.load(command);

        assertFalse(command.isEnabled());
        assertEquals(Rank.HELPER, command.getRequiredRank());
    }

    @Test
    @DisplayName("Sub-commands, nested ones too, read their own settings under their parent's path")
    void subCommandsReadTheirOwnSettings() {
        final TestCommand clan = new TestCommand("clan");
        final TestCommand invite = new TestCommand("invite");
        final TestCommand accept = new TestCommand("accept");
        clan.getSubCommands().add(invite);
        invite.getSubCommands().add(accept);
        config().set("command.clan.invite.enabled", false);
        config().set("command.clan.invite.requiredRank", "PLAYER");
        config().set("command.clan.invite.accept.requiredRank", "MODERATOR");

        loader.load(clan);

        assertFalse(invite.isEnabled());
        assertEquals(Rank.PLAYER, invite.getRequiredRank());
        assertTrue(accept.isEnabled());
        assertEquals(Rank.MODERATOR, accept.getRequiredRank());
    }

    @Test
    @DisplayName("A rank that doesn't exist leaves the command out of the command manager instead of failing the plugin")
    void anUnknownRankSkipsTheCommand() {
        config().set("command.heal.requiredRank", "KING");
        final TestCommand command = new TestCommand("heal");

        loader.load(command);

        assertTrue(commands.getObject("heal").isEmpty());
        assertEquals(0, plugin.getRegisteredCommands());
    }

    @Test
    @DisplayName("Reload re-reads the settings of commands whose package contains the given name, and no others")
    void reloadRereadsOnlyTheGivenPackage() {
        final TestCommand command = new TestCommand("heal");
        loader.load(command);
        config().set("command.heal.requiredRank", "PLAYER");

        loader.reload("me.mykindos.betterpvp.clans");
        assertEquals(Rank.ADMIN, command.getRequiredRank());

        loader.reload("me.mykindos.betterpvp.core");
        assertEquals(Rank.PLAYER, command.getRequiredRank());
    }

    private ExtendedYamlConfiguration config() {
        return plugin.getConfig();
    }

    public static class TestPlugin extends BPvPPlugin {
    }

    static class TestCommand extends Command {

        private final String name;

        TestCommand(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getDescription() {
            return "core.test.command.description";
        }

        @Override
        public void execute(Player player, Client client, String... args) {
        }
    }
}
