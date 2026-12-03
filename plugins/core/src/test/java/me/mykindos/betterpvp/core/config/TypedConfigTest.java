package me.mykindos.betterpvp.core.config;

import lombok.Value;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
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
    private final ArrayList<Reloadable> reloadables = new ArrayList<>();
    private final BPvPPlugin plugin = plugin();

    @Test
    void writesTheDefaultIntoAFileThatLacksIt() {
        final TypedConfig<Wait> config = TypedConfig.of(plugin, "config", Wait::read);

        assertEquals(new Wait(5), config.get());
        assertEquals(5, file.getInt("wait.seconds"));
    }

    @Test
    void aPluginReloadReadsTheFileAgain() {
        final TypedConfig<Wait> config = TypedConfig.of(plugin, "config", Wait::read);
        assertEquals(1, reloadables.size());

        file.set("wait.seconds", 12);
        reloadables.forEach(Reloadable::reload);

        assertEquals(new Wait(12), config.get());
    }

    private BPvPPlugin plugin() {
        final BPvPPlugin plugin = mock(BPvPPlugin.class);
        when(plugin.getReloadables()).thenReturn(reloadables);
        when(plugin.getConfig("config")).thenReturn(file);
        return plugin;
    }

}
