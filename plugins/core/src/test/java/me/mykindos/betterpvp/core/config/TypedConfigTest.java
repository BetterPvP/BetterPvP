package me.mykindos.betterpvp.core.config;

import lombok.Value;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TypedConfigTest {

    @Value
    private static class Wait {
        int seconds;

        static Wait read(ExtendedYamlConfiguration config) {
            return new Wait(config.getOrSaveInt("wait.seconds", 5));
        }
    }

    private final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();
    private final ExtendedYamlConfiguration eventFile = new ExtendedYamlConfiguration();
    private final ArrayList<Reloadable> reloadables = new ArrayList<>();
    private final BPvPPlugin plugin = plugin();

    @Test
    @DisplayName("A missing default is written and only that file is saved")
    void writesTheDefaultIntoAFileThatLacksIt() {
        final TypedConfig<Wait> config = TypedConfig.of(plugin, Wait::read);

        assertEquals(new Wait(5), config.get());
        assertEquals(5, file.getInt("wait.seconds"));
        verify(plugin).saveConfig("config");
        verify(plugin, never()).saveConfig();
        assertFalse(file.hasDefaultsWritten(), "the flag is cleared once the file is saved");
    }

    @Test
    @DisplayName("A file that already has every value is not saved")
    void aCompleteFileIsNotSaved() {
        file.set("wait.seconds", 8);

        final TypedConfig<Wait> config = TypedConfig.of(plugin, Wait::read);
        reloadables.forEach(Reloadable::reload);

        assertEquals(new Wait(8), config.get());
        verify(plugin, never()).saveConfig(anyString());
        verify(plugin, never()).saveConfig();
    }

    @Test
    @DisplayName("A config in another file saves that file, and only on the read that wrote the default")
    void anotherFileSavesItself() {
        TypedConfig.of(plugin, "events/undead-city", Wait::read);
        reloadables.forEach(Reloadable::reload);

        assertEquals(5, eventFile.getInt("wait.seconds"));
        verify(plugin, times(1)).saveConfig("events/undead-city");
        verify(plugin, never()).saveConfig("config");
    }

    @Test
    void aPluginReloadReadsTheFileAgain() {
        final TypedConfig<Wait> config = TypedConfig.of(plugin, Wait::read);
        assertEquals(1, reloadables.size());

        file.set("wait.seconds", 12);
        reloadables.forEach(Reloadable::reload);

        assertEquals(new Wait(12), config.get());
    }

    private BPvPPlugin plugin() {
        final BPvPPlugin plugin = mock(BPvPPlugin.class);
        when(plugin.getReloadables()).thenReturn(reloadables);
        when(plugin.getConfig("config")).thenReturn(file);
        when(plugin.getConfig("events/undead-city")).thenReturn(eventFile);
        return plugin;
    }

}
