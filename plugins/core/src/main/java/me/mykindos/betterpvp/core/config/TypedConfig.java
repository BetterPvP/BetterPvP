package me.mykindos.betterpvp.core.config;

import me.mykindos.betterpvp.core.framework.BPvPPlugin;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * One feature's settings, read from a plugin config file into a typed class and read again when the plugin reloads.
 * <p>
 * Callers hold the {@code TypedConfig} and call {@link #get()} each time they need a value, so a reload reaches
 * them without re-injecting anything. The reader writes each missing default into the file, and the file is saved
 * only when it gained one.
 */
public final class TypedConfig<T> implements Supplier<T> {

    private static final String MAIN_FILE = "config";

    private final BPvPPlugin plugin;
    private final String file;
    private final Function<ExtendedYamlConfiguration, T> reader;
    private volatile T current;

    private TypedConfig(BPvPPlugin plugin, String file, Function<ExtendedYamlConfiguration, T> reader) {
        this.plugin = plugin;
        this.file = file;
        this.reader = reader;
    }

    /**
     * Reads the plugin's {@code config.yml} once when built, and again on every reload of {@code plugin}.
     */
    public static <T> TypedConfig<T> of(BPvPPlugin plugin, Function<ExtendedYamlConfiguration, T> reader) {
        return of(plugin, MAIN_FILE, reader);
    }

    /**
     * Reads {@code file} (without {@code .yml}) now, and again on every reload of {@code plugin}.
     */
    public static <T> TypedConfig<T> of(BPvPPlugin plugin, String file, Function<ExtendedYamlConfiguration, T> reader) {
        final TypedConfig<T> config = new TypedConfig<>(plugin, file, reader);
        config.reload();
        plugin.getReloadables().add(config::reload);
        return config;
    }

    @Override
    public T get() {
        return current;
    }

    public void reload() {
        final ExtendedYamlConfiguration yaml = plugin.getConfig(file);
        current = reader.apply(yaml);
        // Saving rewrites the file, so skip it unless this read added a default the file lacked.
        if (yaml.hasDefaultsWritten()) {
            yaml.clearDefaultsWritten();
            plugin.saveConfig(file);
        }
    }

}
