package me.mykindos.betterpvp.core.locale;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Text that used to be hard-coded English (the settings switches, the salvage confirmation and the drop protection
 * subtitle) is translated in every locale core ships.
 */
class MovedTextKeysTest {

    private static final List<String> KEYS = List.of(
            "core.menu.settings.button.toggle.enable",
            "core.menu.settings.button.toggle.disable",
            "core.salvage.confirm.lines",
            "core.salvage.confirm.1",
            "core.salvage.confirm.2",
            "core.drop-protection.subtitle");

    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms"})
    void everyLocaleHasTheKeys(String locale) throws Exception {
        final Properties properties = new Properties();
        try (InputStream in = getClass().getClassLoader()
                .getResourceAsStream("translations/core_" + locale + ".properties")) {
            assertNotNull(in, locale);
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }

        for (String key : KEYS) {
            final String value = properties.getProperty(key);
            assertTrue(value != null && !value.isBlank(), key + " in " + locale);
        }
    }
}
