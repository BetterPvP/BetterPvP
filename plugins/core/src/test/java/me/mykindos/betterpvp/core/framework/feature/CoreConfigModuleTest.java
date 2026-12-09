package me.mykindos.betterpvp.core.framework.feature;

import dagger.Provides;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Every typed setting core provides is read from core's config.yml, writes its defaults there, and is read again when
 * core reloads.
 */
class CoreConfigModuleTest {

    @Test
    @DisplayName("Each provider reads core's config.yml, fills in its defaults and joins core's reloads")
    void everyProviderReadsCoresConfig() throws ReflectiveOperationException {
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();
        final ArrayList<Reloadable> reloadables = new ArrayList<>();
        final Core core = mock(Core.class);
        when(core.getConfig("config")).thenReturn(file);
        when(core.getReloadables()).thenReturn(reloadables);

        final List<Method> providers = Arrays.stream(CoreConfigModule.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Provides.class))
                .toList();
        for (Method provider : providers) {
            final TypedConfig<?> config = (TypedConfig<?>) provider.invoke(null, core);
            assertNotNull(config.get(), provider.getName());
        }

        assertEquals(20, providers.size());
        assertEquals(providers.size(), reloadables.size());
        assertFalse(file.getKeys(false).isEmpty());
        // The defaults written into the empty file are saved to it
        verify(core, atLeast(1)).saveConfig("config");
    }
}
