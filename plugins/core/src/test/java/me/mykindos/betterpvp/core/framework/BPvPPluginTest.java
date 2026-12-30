package me.mykindos.betterpvp.core.framework;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * How a plugin keeps its config files: one cached copy per file, written back on save, and re-read on reload only when
 * the plugin ships a default for it under {@code configs/}.
 */
class BPvPPluginTest {

    private ServerMock server;
    private TestPlugin plugin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = (TestPlugin) server.getPluginManager().loadPlugin(TestPlugin.class,
                new PluginDescriptionFile("BPvPPluginTest", "test", TestPlugin.class.getName()), new Object[0]);
        plugin.getDataFolder().mkdirs();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A config is read from its file once and the same copy is handed out after that")
    void aConfigIsCached() throws IOException {
        write("settings", "speed: 3\n");

        final ExtendedYamlConfiguration first = plugin.getConfig("settings");
        write("settings", "speed: 9\n");

        assertEquals(3, first.getInt("speed"));
        assertSame(first, plugin.getConfig("settings"));
    }

    @Test
    @DisplayName("getConfig() is the plugin's config.yml")
    void theDefaultConfigIsConfigYml() throws IOException {
        write("config", "name: core\n");

        assertEquals("core", plugin.getConfig().getString("name"));
        assertSame(plugin.getConfig("config"), plugin.getConfig());
    }

    @Test
    @DisplayName("A config with no file and no bundled default fails instead of coming back empty")
    void aMissingConfigWithNoDefaultFails() {
        assertThrows(IllegalArgumentException.class, () -> plugin.getConfig("nowhere"));
    }

    @Test
    @DisplayName("Saving writes every config the plugin has read, defaults it filled in included")
    void saveWritesEveryLoadedConfig() throws IOException {
        write("settings", "speed: 3\n");
        write("other", "colour: red\n");
        plugin.getConfig("settings").getOrSaveInt("added", 5);
        plugin.getConfig("other").set("colour", "blue");

        plugin.saveConfig();

        assertEquals(5, reread("settings").getInt("added"));
        assertEquals(3, reread("settings").getInt("speed"));
        assertEquals("blue", reread("other").getString("colour"));
    }

    @Test
    @DisplayName("Defaults that features save while they enable are written once, when all of them have")
    void featuresShareOneSave() throws IOException {
        write("settings", "speed: 3\n");
        final CoreServices services = mock(CoreServices.class);
        when(services.updateEventExecutor()).thenReturn(mock(UpdateEventExecutor.class));
        final Feature feature = new Feature() {
            @Override
            public void enable() {
                plugin.getConfig("settings").set("added", 5);
                plugin.saveConfig();
                assertFalse(reread("settings").contains("added"));
            }
        };

        plugin.enableFeatures(services, mock(CommandLoader.class), Map.of(feature.getClass(), () -> feature));

        assertEquals(5, reread("settings").getInt("added"));
        plugin.getConfig("settings").set("later", 1);
        plugin.saveConfig();
        assertEquals(1, reread("settings").getInt("later"));
    }

    @Test
    @DisplayName("A file written outside the server isn't re-read on reload unless the plugin ships a default for it")
    void reloadOnlyRereadsConfigsWithADefault() throws IOException {
        write("settings", "speed: 3\n");
        final ExtendedYamlConfiguration before = plugin.getConfig("settings");
        write("settings", "speed: 9\n");

        plugin.reload();

        assertSame(before, plugin.getConfig("settings"));
        assertEquals(3, plugin.getConfig("settings").getInt("speed"));
    }

    @Test
    @DisplayName("A config the plugin ships a default for is read again from its file on reload")
    void reloadRereadsAConfigWithADefault() throws IOException {
        write("rules", "speed: 3\n");
        final ExtendedYamlConfiguration before = plugin.getConfig("rules");
        write("rules", "speed: 9\n");

        plugin.reloadConfig();

        assertNotSame(before, plugin.getConfig("rules"));
        assertEquals(9, plugin.getConfig("rules").getInt("speed"));
    }

    @Test
    @DisplayName("Without webconfig enabled in config.yml, configs come from local files only")
    void noWebConfigByDefault() {
        assertNull(plugin.getWebConfigLoader());
        assertFalse(new File(plugin.getDataFolder(), "config.yml").exists());
    }

    @Test
    @DisplayName("The startup summary counts features and commands across calls")
    void startupCountsAddUp() {
        plugin.recordEnabledFeatures(3);
        plugin.recordEnabledFeatures(2);
        plugin.recordRegisteredCommand();
        plugin.recordRegisteredCommand();

        assertEquals(5, plugin.getEnabledFeatures());
        assertEquals(2, plugin.getRegisteredCommands());
        assertTrue(plugin.getListeners().isEmpty());
        assertTrue(plugin.getReloadables().isEmpty());
    }

    private void write(String name, String yaml) throws IOException {
        Files.writeString(new File(plugin.getDataFolder(), name + ".yml").toPath(), yaml);
    }

    private ExtendedYamlConfiguration reread(String name) {
        return ExtendedYamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), name + ".yml"));
    }

    public static class TestPlugin extends BPvPPlugin {
    }
}
