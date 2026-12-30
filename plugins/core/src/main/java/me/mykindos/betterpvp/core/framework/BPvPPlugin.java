package me.mykindos.betterpvp.core.framework;

import jakarta.inject.Provider;
import lombok.CustomLog;
import lombok.Getter;
import lombok.SneakyThrows;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.config.WebConfigLoader;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

@CustomLog
public abstract class BPvPPlugin extends JavaPlugin {

    /**
     * Store our own list of listeners as spigot does not register them unless they have an active EventHandler
     */
    @Getter
    private final ArrayList<Listener> listeners;

    @Getter
    private final ArrayList<Reloadable> reloadables;

    private final HashMap<String, ExtendedYamlConfiguration> configs;

    @Getter
    private WebConfigLoader webConfigLoader;

    /** Features this plugin enabled, reported in the startup summary. */
    @Getter
    private int enabledFeatures;

    /** Commands this plugin registered, reported in the startup summary. */
    @Getter
    private int registeredCommands;

    /** Registers the commands this plugin's features built. Empty until {@link #enableFeatures} runs. */
    @Getter
    private CommandLoader commandLoader;

    private FeatureRegistry featureRegistry;

    /** Hundreds of features save the config for their defaults, and each save writes every file, so they share one. */
    private boolean enablingFeatures;
    private boolean saveAfterEnabling;

    protected BPvPPlugin() {
        this.listeners = new ArrayList<>();
        this.reloadables = new ArrayList<>();
        this.configs = new HashMap<>();

        File configFile = new File(getDataFolder(), "config.yml");
        if(configFile.exists() && webConfigLoader == null) {
            ExtendedYamlConfiguration config = ExtendedYamlConfiguration.loadConfiguration(configFile);
            String webConfigUrl = config.getString("webconfig.url", "https://betterpvp.net/configs");
            boolean enableWebConfig = config.getBoolean("webconfig.enabled", false);

            if (enableWebConfig && !webConfigUrl.isEmpty()) {
                this.webConfigLoader = new WebConfigLoader(webConfigUrl);
                log.info("Web config loader initialized with URL: {}", webConfigUrl).submit();
            } else {
                log.info("Web config is disabled or URL is not set, using local files only").submit();
                this.webConfigLoader = null;
            }
        }

    }

    @Override
    @NotNull
    public ExtendedYamlConfiguration getConfig() {
        return getConfig("config");
    }

    @SneakyThrows
    @NotNull
    public ExtendedYamlConfiguration getConfig(String configName) {
        if (!configs.containsKey(configName)) {
            File configFile = new File(getDataFolder(), configName + ".yml");
            if (!configFile.exists()) {
                saveResource(configName + ".yml", false);
            }

            ExtendedYamlConfiguration config = ExtendedYamlConfiguration.loadConfiguration(configFile);
            if(this.webConfigLoader != null) {
                config = webConfigLoader.loadConfig(getName().toLowerCase() + "/" + configName, configFile);
            }

            configs.put(configName, config);
        }

        return configs.get(configName);
    }

    @Override
    public void reloadConfig() {

        configs.forEach((key, value) -> {
            File configFile = new File(getDataFolder(), key + ".yml");
            ExtendedYamlConfiguration config = ExtendedYamlConfiguration.loadConfiguration(configFile);

            final InputStream defConfigStream = getResource("configs/" + key + ".yml");
            if (defConfigStream == null) {
                return;
            }

            // Load from local file first, then override with web config if available
            if (webConfigLoader != null) {
                config = webConfigLoader.loadConfig(getName().toLowerCase() + "/" + key, configFile);
            }

            configs.put(key, config);
        });

    }

    @Override
    public void saveConfig() {
        if (enablingFeatures) {
            saveAfterEnabling = true;
            return;
        }
        configs.forEach((key, value) -> {
            try {
                value.save(new File(getDataFolder(), key + ".yml"));
            } catch (IOException e) {
                log.error("Failed to save config file {}", key, e).submit();
            }
        });
    }

    /** Saves one config file (named without {@code .yml}), if it has been loaded. */
    public void saveConfig(String configName) {
        final ExtendedYamlConfiguration config = configs.get(configName);
        if (config == null) {
            return;
        }
        try {
            config.save(new File(getDataFolder(), configName + ".yml"));
        } catch (IOException e) {
            log.error("Failed to save config file {}", configName, e).submit();
        }
    }

    @Override
    public void saveDefaultConfig() {
        try {
            URI uri = Objects.requireNonNull(getClassLoader().getResource("configs")).toURI();
            try (FileSystem fileSystem = FileSystems.newFileSystem(uri, Collections.emptyMap())) {
                Path myPath = fileSystem.getPath("configs");
                walkAndSaveFiles(myPath);
            }
        } catch (URISyntaxException | IOException e) {
            log.error("Failed to save default config files", e).submit();
        }

    }

    private void walkAndSaveFiles(Path path) {
        try (Stream<Path> paths = Files.walk(path)) {
            paths.forEach(file -> {
                if (Files.isRegularFile(file)) {

                    Path filePath = file.subpath(path.getNameCount(), file.getNameCount());
                    Path targetPath = Paths.get(getDataFolder().getAbsolutePath(), filePath.toString());

                    try {

                        Files.createDirectories(targetPath.getParent());
                        if (!Files.exists(targetPath)) { // Check if the file already exists
                            Files.copy(file, targetPath);
                        }
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }

                }
            });
        } catch (IOException e) {
            log.error("Failed to walk and save config files", e).submit();
        }
    }

    public void reload() {
        // Reset web config loader status to try fetching from web again
        if (webConfigLoader != null) {
            webConfigLoader.resetWebConfigStatus();
            log.info("Reset web config loader status, will try to fetch from web again").submit();
        }

        reloadConfig();
    }

    /** Builds and registers the features that belong on this server, with their commands in this plugin's name. */
    protected void enableFeatures(@NotNull CoreServices services, @NotNull Map<Class<?>, Provider<Feature>> features) {
        enableFeatures(services, new CommandLoader(this, services.commandManager(), services.clientManager()), features);
    }

    protected void enableFeatures(@NotNull CoreServices services, @NotNull CommandLoader commands,
                                  @NotNull Map<Class<?>, Provider<Feature>> features) {
        commandLoader = commands;
        featureRegistry = new FeatureRegistry(this, commands, services);
        enablingFeatures = true;
        try {
            featureRegistry.enable(features);
        } finally {
            enablingFeatures = false;
            if (saveAfterEnabling) {
                saveConfig();
            }
        }
    }

    /** Disables what {@link #enableFeatures} enabled. Does nothing if the plugin stopped before it got that far. */
    protected void disableFeatures() {
        if (featureRegistry != null) {
            featureRegistry.disable();
        }
    }

    /** Re-reads the enabled flag and required rank of this plugin's commands. */
    public void reloadCommands() {
        if (commandLoader != null) {
            commandLoader.reload(getClass().getPackageName());
        }
    }

    public void recordEnabledFeatures(int count) {
        enabledFeatures += count;
    }

    public void recordRegisteredCommand() {
        registeredCommands++;
    }
}
