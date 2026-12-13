package me.mykindos.betterpvp.core.config;

import lombok.CustomLog;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;
import java.util.Objects;

@CustomLog
public class ExtendedYamlConfiguration extends YamlConfiguration {

    // Set when a getOrSave read writes a missing default, so the owner knows the file needs saving.
    private boolean defaultsWritten;

    @NotNull
    public static ExtendedYamlConfiguration loadConfiguration(@NotNull File file) {
        ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();

        try {
            config.load(file);
        } catch (FileNotFoundException ignored) {
            log.error("Could not find config file {}", file).submit();
        } catch (IOException | InvalidConfigurationException ex) {
            log.error("Cannot load " + file, ex).submit();
        }

        return config;
    }

    @Override
    @Nullable
    public ConfigurationSection getConfigurationSection(@NotNull String path) {
        Object val = get(path);
        return (val instanceof ConfigurationSection) ? (ConfigurationSection) val : null;
    }

    public String getOrSaveString(@NotNull String path, String defaultValue) {
        if (isSet(path)) {
            return getString(path);
        } else {
            saveDefault(path, defaultValue);
            return defaultValue;
        }
    }

    // A value that isn't a number reads as the default, as getOrSaveObject does.
    public int getOrSaveInt(@NotNull String path, int defaultValue) {
        if (isSet(path)) {
            return getInt(path, defaultValue);
        } else {
            saveDefault(path, defaultValue);
            return defaultValue;
        }
    }

    public double getOrSaveDouble(@NotNull String path, double defaultValue) {
        if (isSet(path)) {
            return getDouble(path, defaultValue);
        } else {
            saveDefault(path, defaultValue);
            return defaultValue;
        }
    }

    public boolean getOrSaveBoolean(@NotNull String path, boolean defaultValue) {
        if (isSet(path)) {
            return getBoolean(path);
        } else {
            saveDefault(path, defaultValue);
            return defaultValue;
        }
    }

    public List<Float> getOrSaveFloatList(@NotNull String path, @NotNull List<Float> defaultValue) {
        if (isSet(path)) {
            return getFloatList(path);
        } else {
            saveDefault(path, defaultValue);
            return defaultValue;
        }
    }

    @SuppressWarnings("unchecked")
    @NotNull
    public <T> T getOrSaveObject(@NotNull String path, @NotNull Object defaultValue, Class<T> type) {
        if (!isSet(path)) {
            saveDefault(path, defaultValue);
        }

        if (type == List.class) {
            return (T) Objects.requireNonNull(getList(path));
        }

        if (type == Double.class) {
            return (T) Double.valueOf(getDouble(path, defaultValue instanceof String string ? Double.valueOf(string) : ((Double) defaultValue)));
        }

        if (type == Integer.class) {
            return (T) Integer.valueOf(getInt(path, defaultValue instanceof String string ? Integer.valueOf(string) : ((Integer) defaultValue)));
        }

        if (type == Byte.class) {
            return (T) Byte.valueOf((byte) getInt(path, defaultValue instanceof String string ? Byte.valueOf(string) : ((Byte) defaultValue)));
        }

        if (type == Float.class) {
            return (T) Float.valueOf(Double.valueOf(getDouble(path, defaultValue instanceof String string ? Double.parseDouble(string) : ((Float) defaultValue).doubleValue())).floatValue());
        }

        if (type == Long.class) {
            return (T) Long.valueOf(getLong(path, defaultValue instanceof String string ? Long.valueOf(string) : ((Long) defaultValue)));
        }

        if (type == Short.class) {
            return (T) Short.valueOf((short) getInt(path, defaultValue instanceof String string ? Short.valueOf(string) : ((Short) defaultValue)));
        }

        var result = getObject(path, type);
        return result == null ? (T) defaultValue : result;
    }

    /**
     * Whether a getOrSave read has written a missing default since the last {@link #clearDefaultsWritten()}.
     */
    public boolean hasDefaultsWritten() {
        return defaultsWritten;
    }

    public void clearDefaultsWritten() {
        defaultsWritten = false;
    }

    private void saveDefault(String path, Object defaultValue) {
        set(path, defaultValue);
        defaultsWritten = true;
    }

    public ConfigurationSection getOrCreateSection(String path) {
        ConfigurationSection section = getConfigurationSection(path);
        if (section == null) {
            section = createSection(path);
        }
        return section;
    }

}
