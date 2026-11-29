package me.mykindos.betterpvp.core.config;

import me.mykindos.betterpvp.core.framework.BPvPPlugin;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * One feature's settings, read from a plugin config file into a record and read again when the plugin reloads.
 * <p>
 * Callers hold the {@code TypedConfig} and call {@link #get()} each time they need a value, so a reload reaches
 * them without re-injecting anything. The reader writes each default into the file the first time it is missing,
 * the way {@code @Config} fields did.
 * <p>
 * It registers {@link #reload()} as a lambda rather than implementing {@code Reloadable}, because the listener
 * loaders build every {@code Reloadable} in their package through Guice.
 */
public final class TypedConfig<T> implements Supplier<T> {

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
        current = reader.apply(plugin.getConfig(file));
        plugin.saveConfig();
    }

}
