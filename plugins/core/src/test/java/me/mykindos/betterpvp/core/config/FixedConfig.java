package me.mykindos.betterpvp.core.config;

import java.util.function.Supplier;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Typed settings for a test, without a plugin or a config file behind them.
 */
public final class FixedConfig {

    private FixedConfig() {
    }

    public static <T> TypedConfig<T> of(T value) {
        return from(() -> value);
    }

    /**
     * Settings a test can change between steps, read from {@code settings} each time.
     */
    @SuppressWarnings("unchecked")
    public static <T> TypedConfig<T> from(Supplier<T> settings) {
        final TypedConfig<T> config = mock(TypedConfig.class);
        when(config.get()).thenAnswer(invocation -> settings.get());
        return config;
    }

}
